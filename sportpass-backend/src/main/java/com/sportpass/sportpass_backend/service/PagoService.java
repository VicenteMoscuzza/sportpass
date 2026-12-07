package com.sportpass.sportpass_backend.service;

import com.mercadopago.MercadoPagoConfig;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.client.preference.*;
import com.mercadopago.exceptions.MPApiException;
import com.mercadopago.exceptions.MPException;
import com.mercadopago.net.MPSearchRequest;
import com.mercadopago.resources.payment.Payment;
import com.mercadopago.resources.preference.Preference;
import com.sportpass.sportpass_backend.dto.CompraDTO;
import com.sportpass.sportpass_backend.model.Compra;
import com.sportpass.sportpass_backend.model.Entrada;
import com.sportpass.sportpass_backend.model.EventoZona;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Integración con Mercado Pago.
 * Regla de oro: nunca se confía en lo que manda el navegador ni en el cuerpo del webhook;
 * el estado del pago siempre se consulta a la API de Mercado Pago con nuestro access token.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PagoService {

    @Value("${mercadopago.access-token}")
    private String accessToken;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    /** URL pública del backend (ej. un túnel ngrok). Si está vacía, no se usa webhook. */
    @Value("${app.public-url:}")
    private String publicUrl;

    @Value("${app.reserva-minutos}")
    private int reservaMinutos;

    private final CompraService compraService;

    @PostConstruct
    public void init() {
        MercadoPagoConfig.setAccessToken(accessToken);
    }

    /** Reserva los lugares y crea la preferencia de pago. Si Mercado Pago falla, libera la reserva. */
    public CompraDTO.PagoResponse iniciarPago(CompraDTO.PagoRequest request, String emailUsuario) {
        Compra compra = compraService.reservar(request, emailUsuario);
        try {
            Preference preference = new PreferenceClient().create(armarPreferencia(compra));
            compraService.guardarPreferencia(compra.getId(), preference.getId(), preference.getInitPoint());

            CompraDTO.PagoResponse response = new CompraDTO.PagoResponse();
            // Con credenciales de un usuario de prueba, init_point abre el checkout de prueba
            // (no se cobra dinero real). sandbox_init_point es para las credenciales TEST- viejas
            // y con usuarios de prueba da errores al iniciar sesión o pagar.
            response.setCheckoutUrl(preference.getInitPoint());
            response.setPreferenceId(preference.getId());
            return response;
        } catch (MPApiException e) {
            log.error("Error de Mercado Pago creando preferencia: {}", e.getApiResponse().getContent());
            compraService.expirar(compra.getId(), false);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No se pudo iniciar el pago");
        } catch (MPException e) {
            log.error("Error creando preferencia de pago", e);
            compraService.expirar(compra.getId(), false);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No se pudo iniciar el pago");
        }
    }

    private PreferenceRequest armarPreferencia(Compra compra) {
        List<Entrada> entradas = compra.getEntradas();
        EventoZona eventoZona = entradas.get(0).getEventoZona();
        int cantidad = entradas.size();

        PreferenceItemRequest item = PreferenceItemRequest.builder()
                .title(eventoZona.getEvento().getNombre() + " - " + eventoZona.getZona().getNombre())
                .quantity(cantidad)
                .unitPrice(eventoZona.getPrecio())
                .currencyId("ARS")
                .build();

        String resultado = frontendUrl + "/checkout/resultado";
        PreferenceBackUrlsRequest backUrls = PreferenceBackUrlsRequest.builder()
                .success(resultado)
                .failure(resultado)
                .pending(resultado)
                .build();

        // La preferencia vence antes que la reserva, así no se puede pagar algo ya liberado.
        // (Sin expirationDateFrom: si el reloj de Mercado Pago va unos segundos atrasado,
        // el link quedaba "todavía no disponible".)
        OffsetDateTime ahora = OffsetDateTime.now();
        PreferenceRequest.PreferenceRequestBuilder builder = PreferenceRequest.builder()
                .items(List.of(item))
                .backUrls(backUrls)
                .externalReference(String.valueOf(compra.getId()))
                .expires(true)
                .expirationDateTo(ahora.plusMinutes(CompraService.minutosLinkDePago(reservaMinutos)));

        // Con el pago aprobado, Mercado Pago vuelve solo al sitio (sin que el usuario toque
        // "Volver al sitio"). Mercado Pago solo lo acepta con una URL https pública; en
        // localhost se deja el botón manual, porque si no rechaza la preferencia.
        if (frontendUrl.startsWith("https://")) {
            builder.autoReturn("approved");
        }

        if (publicUrl != null && !publicUrl.isBlank()) {
            builder.notificationUrl(publicUrl.replaceAll("/+$", "") + "/api/pagos/webhook");
        }
        return builder.build();
    }

    /** Llamado por el webhook: consulta el pago a Mercado Pago y lo aplica a su compra. */
    public void procesarNotificacionDePago(Long paymentId) throws MPException, MPApiException {
        Payment pago = new PaymentClient().get(paymentId);
        aplicar(pago);
    }

    /**
     * Llamado desde la pantalla de resultado: el usuario vuelve de Mercado Pago con un payment_id.
     * Se consulta el pago y se verifica que corresponda a SU compra antes de aplicarlo.
     */
    public CompraDTO.CompraResponse verificarPago(Long compraId, Long paymentId, String emailUsuario) {
        compraService.buscarDelUsuario(compraId, emailUsuario); // 404 si no es suya

        if (paymentId != null) {
            try {
                Payment pago = new PaymentClient().get(paymentId);
                if (String.valueOf(compraId).equals(pago.getExternalReference())) {
                    aplicar(pago);
                } else {
                    log.warn("payment_id {} no corresponde a la compra {}", paymentId, compraId);
                }
            } catch (MPApiException e) {
                log.warn("No se pudo consultar el pago {}: {}", paymentId, e.getApiResponse().getContent());
            } catch (MPException e) {
                log.warn("No se pudo consultar el pago {}", paymentId, e);
            }
        }
        return compraService.obtenerParaUsuario(compraId, emailUsuario);
    }

    /**
     * Antes de vencer una reserva, pregunta a Mercado Pago si hay un pago para esa compra.
     * Sirve cuando el webhook no llegó (por ejemplo en localhost) y el usuario no volvió a la página.
     */
    public void buscarYAplicarPago(Long compraId) throws MPException, MPApiException {
        MPSearchRequest busqueda = MPSearchRequest.builder()
                .filters(Map.of("external_reference", String.valueOf(compraId)))
                .limit(10)
                .offset(0)
                .build();
        List<Payment> pagos = new PaymentClient().search(busqueda).getResults();
        if (pagos == null || pagos.isEmpty()) return;

        Payment elegido = pagos.stream()
                .filter(p -> "approved".equals(p.getStatus()))
                .findFirst()
                .orElse(pagos.get(0));
        aplicar(elegido);
    }

    private void aplicar(Payment pago) {
        Long compraId;
        try {
            compraId = Long.parseLong(pago.getExternalReference());
        } catch (NumberFormatException | NullPointerException e) {
            log.warn("Pago {} sin external_reference válida: {}", pago.getId(), pago.getExternalReference());
            return;
        }
        BigDecimal monto = pago.getTransactionAmount();
        compraService.aplicarPago(compraId, pago.getId(), pago.getStatus(), monto, pago.getCurrencyId());
    }
}
