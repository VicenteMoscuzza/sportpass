package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.dto.CompraDTO;
import com.sportpass.sportpass_backend.model.*;
import com.sportpass.sportpass_backend.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Ciclo de vida de una compra:
 *  1. reservar()      -> PENDIENTE: descuenta el lugar (con bloqueo de fila) mientras el usuario paga.
 *  2. aplicarPago()   -> APROBADA solo con un pago que el backend consultó a Mercado Pago;
 *                        RECHAZADA si el pago falló (y libera el lugar).
 *  3. expirar()       -> EXPIRADA si nunca se pagó (y libera el lugar).
 * No existe ningún endpoint que cree una compra aprobada directamente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CompraService {

    public static final int MAX_ENTRADAS_POR_COMPRA = 10;

    private final CompraRepository compraRepository;
    private final EntradaRepository entradaRepository;
    private final EventoZonaRepository eventoZonaRepository;
    private final AsientoRepository asientoRepository;
    private final UsuarioRepository usuarioRepository;

    // ------------------------------------------------------------------ reserva

    @Transactional
    public Compra reservar(CompraDTO.PagoRequest request, String emailUsuario) {
        Usuario usuario = usuarioRepository.findByEmail(emailUsuario)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));

        if (request.getEventoZonaId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falta la zona");
        }

        // Bloqueo la fila de la zona: las compras concurrentes de esta zona esperan acá.
        EventoZona eventoZona = eventoZonaRepository.findByIdForUpdate(request.getEventoZonaId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Zona no encontrada"));

        Evento evento = eventoZona.getEvento();
        if (evento.getEstado() != Evento.Estado.ACTIVO || evento.getFecha().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El evento no está a la venta");
        }

        boolean esGeneral = esZonaGeneral(eventoZona.getZona());
        int cantidad = esGeneral ? validarCantidad(request.getCantidad()) : 1; // VIP: un asiento por compra

        int disponible = eventoZona.getCapacidadDisponible() == null ? 0 : eventoZona.getCapacidadDisponible();
        if (disponible < cantidad) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No hay suficiente disponibilidad");
        }

        Asiento asiento = esGeneral
                ? buscarAsientoGeneral(eventoZona)
                : buscarAsientoNumeradoLibre(eventoZona, request.getAsientoId());

        Compra compra = new Compra();
        compra.setUsuario(usuario);
        compra.setEstado(Compra.Estado.PENDIENTE);
        // El precio sale siempre de la base, nunca del cliente.
        compra.setTotal(eventoZona.getPrecio().multiply(BigDecimal.valueOf(cantidad)));
        compra = compraRepository.save(compra);

        List<Entrada> entradas = new ArrayList<>();
        for (int i = 0; i < cantidad; i++) {
            Entrada entrada = new Entrada();
            entrada.setCompra(compra);
            entrada.setAsiento(asiento);
            entrada.setEventoZona(eventoZona);
            entrada.setCodigoQr(UUID.randomUUID().toString());
            entradas.add(entradaRepository.save(entrada));
        }
        compra.setEntradas(entradas);

        eventoZona.setCapacidadDisponible(disponible - cantidad);
        eventoZonaRepository.save(eventoZona);

        return compra;
    }

    @Transactional
    public void guardarPreferencia(Long compraId, String preferenceId) {
        compraRepository.findById(compraId).ifPresent(c -> c.setMercadoPagoId(preferenceId));
    }

    // ------------------------------------------------------------------ resultado del pago

    /**
     * Aplica el estado de un pago YA CONSULTADO a la API de Mercado Pago.
     * Es idempotente: el webhook y la pantalla de resultado pueden llamarlo las veces que sea.
     */
    @Transactional
    public void aplicarPago(Long compraId, Long paymentId, String statusMp, BigDecimal montoPagado, String moneda) {
        Compra compra = compraRepository.findByIdForUpdate(compraId).orElse(null);
        if (compra == null) {
            log.warn("Pago {} referencia a la compra {} que no existe", paymentId, compraId);
            return;
        }

        if (compra.getEstado() != Compra.Estado.PENDIENTE) {
            if ("approved".equals(statusMp) && compra.getEstado() != Compra.Estado.APROBADA) {
                log.error("Pago {} aprobado para la compra {} en estado {}: requiere revisión / reembolso manual",
                        paymentId, compraId, compra.getEstado());
            }
            return;
        }

        switch (statusMp) {
            case "approved" -> {
                boolean montoOk = montoPagado != null && montoPagado.compareTo(compra.getTotal()) >= 0;
                boolean monedaOk = "ARS".equals(moneda);
                if (!montoOk || !monedaOk) {
                    log.error("Pago {} de la compra {} no coincide: pagó {} {} y el total es {} ARS",
                            paymentId, compraId, montoPagado, moneda, compra.getTotal());
                    return;
                }
                compra.setEstado(Compra.Estado.APROBADA);
                compra.setMercadoPagoId(String.valueOf(paymentId));
            }
            case "rejected", "cancelled", "refunded", "charged_back" -> {
                compra.setEstado(Compra.Estado.RECHAZADA);
                compra.setMercadoPagoId(String.valueOf(paymentId));
                liberarLugares(compra);
            }
            default -> { /* pending / in_process / authorized: seguimos esperando */ }
        }
    }

    /** Vence una reserva que no se pagó a tiempo. */
    @Transactional
    public void expirar(Long compraId) {
        Compra compra = compraRepository.findByIdForUpdate(compraId).orElse(null);
        if (compra == null || compra.getEstado() != Compra.Estado.PENDIENTE) return;
        compra.setEstado(Compra.Estado.EXPIRADA);
        liberarLugares(compra);
        log.info("Compra {} expirada, lugares liberados", compraId);
    }

    @Transactional(readOnly = true)
    public List<Long> idsPendientesAnterioresA(LocalDateTime limite) {
        return compraRepository.findByEstadoAndFechaBefore(Compra.Estado.PENDIENTE, limite)
                .stream().map(Compra::getId).toList();
    }

    @Transactional(readOnly = true)
    public CompraDTO.CompraResponse obtenerParaUsuario(Long compraId, String emailUsuario) {
        Compra compra = buscarDelUsuario(compraId, emailUsuario);
        return toResponse(compra);
    }

    /** Verifica que la compra exista y sea del usuario logueado (si no, 404 para no revelar ids ajenos). */
    @Transactional(readOnly = true)
    public Compra buscarDelUsuario(Long compraId, String emailUsuario) {
        Compra compra = compraRepository.findById(compraId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compra no encontrada"));
        if (!compra.getUsuario().getEmail().equals(emailUsuario)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Compra no encontrada");
        }
        return compra;
    }

    // ------------------------------------------------------------------ helpers

    /** Devuelve el lugar a la zona. Se llama con la compra ya bloqueada. */
    private void liberarLugares(Compra compra) {
        List<Entrada> entradas = entradaRepository.findByCompraId(compra.getId());
        if (entradas.isEmpty()) return;
        EventoZona eventoZona = eventoZonaRepository.findByIdForUpdate(entradas.get(0).getEventoZona().getId())
                .orElseThrow();
        int actual = eventoZona.getCapacidadDisponible() == null ? 0 : eventoZona.getCapacidadDisponible();
        eventoZona.setCapacidadDisponible(actual + entradas.size());
        eventoZonaRepository.save(eventoZona);
        // Las entradas quedan como historial; como la compra ya no está PENDIENTE/APROBADA,
        // el asiento deja de contar como ocupado.
    }

    /** Misma regla que usa EventoService para marcar zonas generales vs. numeradas (VIP / palcos). */
    public static boolean esZonaGeneral(Zona zona) {
        String nombre = zona.getNombre().toLowerCase();
        return !nombre.contains("vip") && !nombre.contains("palco");
    }

    private int validarCantidad(Integer cantidad) {
        if (cantidad == null || cantidad < 1 || cantidad > MAX_ENTRADAS_POR_COMPRA) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La cantidad debe estar entre 1 y " + MAX_ENTRADAS_POR_COMPRA);
        }
        return cantidad;
    }

    private Asiento buscarAsientoGeneral(EventoZona eventoZona) {
        return asientoRepository.findByZonaId(eventoZona.getZona().getId()).stream()
                .filter(a -> "GENERAL".equals(a.getFila()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Asiento general no encontrado"));
    }

    private Asiento buscarAsientoNumeradoLibre(EventoZona eventoZona, Long asientoId) {
        if (asientoId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tenés que elegir un asiento");
        }
        Asiento asiento = asientoRepository.findById(asientoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asiento no encontrado"));
        // Evita comprar un asiento de otra zona pagando el precio de esta.
        if (!asiento.getZona().getId().equals(eventoZona.getZona().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El asiento no pertenece a la zona");
        }
        // Seguro gracias al bloqueo de la zona: nadie más puede estar reservando este asiento ahora.
        if (entradaRepository.existsByAsientoIdAndEventoZonaEventoIdAndCompraEstadoIn(
                asiento.getId(), eventoZona.getEvento().getId(), Compra.ESTADOS_QUE_OCUPAN)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El asiento ya está ocupado");
        }
        return asiento;
    }

    private CompraDTO.CompraResponse toResponse(Compra compra) {
        CompraDTO.CompraResponse response = new CompraDTO.CompraResponse();
        response.setId(compra.getId());
        response.setEstado(compra.getEstado().name());
        response.setTotal(compra.getTotal().doubleValue());
        // Las entradas (y sus códigos QR) solo se muestran si la compra está pagada.
        if (compra.getEstado() != Compra.Estado.APROBADA) {
            response.setEntradas(Collections.emptyList());
            return response;
        }
        response.setEntradas(entradaRepository.findByCompraId(compra.getId()).stream().map(e -> {
            CompraDTO.CompraResponse.EntradaInfo info = new CompraDTO.CompraResponse.EntradaInfo();
            info.setId(e.getId());
            info.setZonaNombre(e.getEventoZona().getZona().getNombre());
            info.setFila(e.getAsiento().getFila());
            info.setNumero(e.getAsiento().getNumero());
            info.setCodigoQr(e.getCodigoQr());
            return info;
        }).toList());
        return response;
    }

    // ------------------------------------------------------------------ admin

    @Transactional(readOnly = true)
    public List<CompraDTO.CompraAdminResumen> listarComprasAdmin() {
        return compraRepository.findAll(Sort.by(Sort.Direction.DESC, "fecha")).stream()
                .map(this::toCompraAdminResumen)
                .toList();
    }

    private CompraDTO.CompraAdminResumen toCompraAdminResumen(Compra c) {
        CompraDTO.CompraAdminResumen dto = new CompraDTO.CompraAdminResumen();
        dto.setId(c.getId());
        dto.setUsuarioEmail(c.getUsuario().getEmail());
        dto.setUsuarioNombre(c.getUsuario().getNombre());
        dto.setFecha(c.getFecha());
        dto.setEstado(c.getEstado() != null ? c.getEstado().name() : null);
        dto.setTotal(c.getTotal() != null ? c.getTotal().doubleValue() : null);

        List<Entrada> entradas = c.getEntradas();
        if (entradas == null || entradas.isEmpty()) {
            dto.setEntradas(Collections.emptyList());
            return dto;
        }

        dto.setEntradas(entradas.stream().map(this::toEntradaAdminResumen).toList());
        return dto;
    }

    private CompraDTO.EntradaAdminResumen toEntradaAdminResumen(Entrada e) {
        CompraDTO.EntradaAdminResumen dto = new CompraDTO.EntradaAdminResumen();
        dto.setId(e.getId());
        dto.setEventoNombre(e.getEventoZona().getEvento().getNombre());
        dto.setZonaNombre(e.getEventoZona().getZona().getNombre());
        dto.setFila(e.getAsiento().getFila());
        dto.setNumero(e.getAsiento().getNumero());
        dto.setCodigoQr(e.getCodigoQr());
        return dto;
    }
}
