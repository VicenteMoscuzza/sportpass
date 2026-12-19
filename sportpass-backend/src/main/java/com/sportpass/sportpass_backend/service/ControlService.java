package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.dto.ControlDTO;
import com.sportpass.sportpass_backend.dto.ControlDTO.Resultado;
import com.sportpass.sportpass_backend.model.Compra;
import com.sportpass.sportpass_backend.model.Entrada;
import com.sportpass.sportpass_backend.model.Evento;
import com.sportpass.sportpass_backend.model.Usuario;
import com.sportpass.sportpass_backend.repository.EntradaRepository;
import com.sportpass.sportpass_backend.repository.EventoRepository;
import com.sportpass.sportpass_backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Validación de entradas en la puerta del estadio (rol STAFF o ADMIN).
 * Cada QR sirve para un solo ingreso: el ingreso se marca con un UPDATE condicional,
 * así que si dos puertas escanean el mismo código a la vez, entra una sola persona.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ControlService {

    /** Eventos que se ofrecen para controlar: desde los que empezaron hace unas horas en adelante. */
    private static final int HORAS_HACIA_ATRAS = 12;
    private static final int MAX_EVENTOS = 30;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("d/M 'a las' HH:mm");

    private final EntradaRepository entradaRepository;
    private final EventoRepository eventoRepository;
    private final UsuarioRepository usuarioRepository;

    @Transactional(readOnly = true)
    public List<ControlDTO.EventoControl> eventosParaControlar() {
        return eventoRepository.findAllByOrderByFechaAsc().stream()
                .filter(e -> e.getEstado() != Evento.Estado.CANCELADO)
                .filter(e -> e.getFecha().isAfter(LocalDateTime.now().minusHours(HORAS_HACIA_ATRAS)))
                .limit(MAX_EVENTOS)
                .map(e -> {
                    ControlDTO.Contador c = contador(e.getId());
                    return new ControlDTO.EventoControl(e.getId(), e.getNombre(), e.getFecha(), e.getEstado().name(),
                            e.getEstadio().getNombre(), c.vendidas(), c.ingresadas());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public ControlDTO.Contador contador(Long eventoId) {
        return new ControlDTO.Contador(
                entradaRepository.countByEventoZonaEventoIdAndCompraEstadoAndIngresadaEnIsNotNull(eventoId, Compra.Estado.APROBADA),
                entradaRepository.countByEventoZonaEventoIdAndCompraEstado(eventoId, Compra.Estado.APROBADA));
    }

    @Transactional
    public ControlDTO.Validacion validar(ControlDTO.ValidarRequest request, String emailStaff) {
        if (request.eventoId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elegí el evento que estás controlando");
        }
        String codigo = request.codigo() == null ? "" : request.codigo().trim();
        if (codigo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falta el código de la entrada");
        }
        Evento evento = eventoRepository.findById(request.eventoId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento no encontrado"));
        Usuario staff = usuarioRepository.findByEmail(emailStaff)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));

        Entrada entrada = entradaRepository.findByCodigoQr(codigo).orElse(null);
        if (entrada == null) {
            return registrar(sinEntrada(codigo, evento.getId()), staff, evento);
        }

        Evento eventoEntrada = entrada.getEventoZona().getEvento();
        if (!eventoEntrada.getId().equals(evento.getId())) {
            return registrar(respuesta(Resultado.OTRO_EVENTO, "Entrada de otro evento",
                    "Es para " + eventoEntrada.getNombre() + " (" + FECHA_HORA.format(eventoEntrada.getFecha()) + ").",
                    entrada, evento.getId()), staff, evento);
        }
        if (entrada.getCompra().getEstado() != Compra.Estado.APROBADA) {
            return registrar(respuesta(Resultado.NO_PAGADA, "Entrada no pagada",
                    "La compra no está aprobada (" + entrada.getCompra().getEstado().name().toLowerCase() + ").",
                    entrada, evento.getId()), staff, evento);
        }
        if (evento.getEstado() == Evento.Estado.CANCELADO) {
            return registrar(respuesta(Resultado.EVENTO_CANCELADO, "Evento cancelado",
                    "Las entradas de este evento quedaron sin efecto.", entrada, evento.getId()), staff, evento);
        }
        if (entrada.getIngresadaEn() != null) {
            return registrar(yaIngresada(entrada, evento.getId()), staff, evento);
        }

        // Datos para mostrar, leídos antes del UPDATE (que limpia el contexto de persistencia).
        String zona = zona(entrada);
        String lugar = lugar(entrada);
        String titular = entrada.getCompra().getUsuario().getNombre();
        LocalDateTime ahora = LocalDateTime.now();

        int marcadas = entradaRepository.marcarIngreso(entrada.getId(), ahora, staff);
        if (marcadas == 0) {
            // Otra puerta la validó en este mismo instante.
            Entrada actual = entradaRepository.findById(entrada.getId()).orElseThrow();
            return registrar(yaIngresada(actual, evento.getId()), staff, evento);
        }
        return registrar(new ControlDTO.Validacion(Resultado.VALIDA, "Puede ingresar", null, codigo,
                zona, lugar, titular, ahora, staff.getNombre(), contador(evento.getId())), staff, evento);
    }

    private ControlDTO.Validacion yaIngresada(Entrada entrada, Long eventoId) {
        String quien = entrada.getIngresadaPor() == null ? null : entrada.getIngresadaPor().getNombre();
        String detalle = "Se usó a las " + HORA.format(entrada.getIngresadaEn())
                + (quien == null ? "" : " (validó " + quien + ")") + ".";
        return new ControlDTO.Validacion(Resultado.YA_INGRESADA, "Ya ingresó", detalle, entrada.getCodigoQr(),
                zona(entrada), lugar(entrada), entrada.getCompra().getUsuario().getNombre(),
                entrada.getIngresadaEn(), quien, contador(eventoId));
    }

    private ControlDTO.Validacion respuesta(Resultado resultado, String titulo, String detalle,
                                           Entrada entrada, Long eventoId) {
        return new ControlDTO.Validacion(resultado, titulo, detalle, entrada.getCodigoQr(),
                zona(entrada), lugar(entrada), entrada.getCompra().getUsuario().getNombre(),
                entrada.getIngresadaEn(), null, contador(eventoId));
    }

    private ControlDTO.Validacion sinEntrada(String codigo, Long eventoId) {
        return new ControlDTO.Validacion(Resultado.INEXISTENTE, "Código no válido",
                "No hay ninguna entrada con ese código.", codigo, null, null, null, null, null, contador(eventoId));
    }

    /** Deja registro de cada intento (útil para revisar problemas en la puerta). */
    private ControlDTO.Validacion registrar(ControlDTO.Validacion v, Usuario staff, Evento evento) {
        log.info("Control de ingreso: evento {} · staff {} · resultado {} · código {}",
                evento.getId(), staff.getId(), v.resultado(), v.codigo());
        return v;
    }

    private static String zona(Entrada e) {
        return e.getEventoZona().getZona().getNombre();
    }

    private static String lugar(Entrada e) {
        return "GENERAL".equals(e.getAsiento().getFila())
                ? "Entrada general"
                : "Palco " + e.getAsiento().getFila() + " · Asiento " + e.getAsiento().getNumero();
    }
}
