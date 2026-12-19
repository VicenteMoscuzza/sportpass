package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.dto.EventoDTO;
import com.sportpass.sportpass_backend.model.Evento;
import com.sportpass.sportpass_backend.repository.EventoRepository;
import com.sportpass.sportpass_backend.repository.EventoZonaRepository;
import com.sportpass.sportpass_backend.model.*;
import com.sportpass.sportpass_backend.repository.*;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EventoService {

    private final EventoRepository eventoRepository;
    private final EventoZonaRepository eventoZonaRepository;
    private final EstadioRepository estadioRepository;
    private final ZonaRepository zonaRepository;
    private final EntradaRepository entradaRepository;
    private final NotificacionService notificacionService;
    private final EnlacesEvento enlaces;

    private static final java.time.format.DateTimeFormatter FECHA_AVISO =
            java.time.format.DateTimeFormatter.ofPattern("d/M 'a las' HH:mm");

    public List<EventoDTO.EventoResumen> getProximosEventos() {
        List<Evento> eventos = eventoRepository
                .findByEstadoAndFechaAfterOrderByFechaAsc(
                        Evento.Estado.ACTIVO,
                        LocalDateTime.now()
                );

        return eventos.stream().map(this::toResumen).toList();
    }

    /** Admin: todos los eventos (pasados, cancelados, etc.) con las entradas vendidas. */
    public List<EventoDTO.EventoResumen> listarTodosAdmin() {
        return eventoRepository.findAllByOrderByFechaAsc().stream().map(evento -> {
            EventoDTO.EventoResumen dto = toResumen(evento);
            dto.setEntradasVendidas(entradaRepository.countByEventoZonaEventoIdAndCompraEstado(
                    evento.getId(), Compra.Estado.APROBADA));
            dto.setEntradasIngresadas(entradaRepository.countByEventoZonaEventoIdAndCompraEstadoAndIngresadaEnIsNotNull(
                    evento.getId(), Compra.Estado.APROBADA));
            return dto;
        }).toList();
    }

    private Evento buscar(Long id) {
        return eventoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento no encontrado"));
    }

    private EventoDTO.EventoResumen toResumen(Evento evento) {
        EventoDTO.EventoResumen dto = new EventoDTO.EventoResumen();
        dto.setId(evento.getId());
        dto.setNombre(evento.getNombre());
        dto.setDescripcion(evento.getDescripcion());
        dto.setFecha(evento.getFecha());
        dto.setEstado(evento.getEstado().name());
        dto.setEstadioNombre(evento.getEstadio().getNombre());
        dto.setEstadioCiudad(evento.getEstadio().getCiudad());

        eventoZonaRepository.findByEventoId(evento.getId())
                .stream()
                .map(ez -> ez.getPrecio().doubleValue())
                .min(Double::compareTo)
                .ifPresent(dto::setPrecioDesde);

        return dto;
    }
    public EventoDTO.EventoDetalle getEventoById(Long id) {
        Evento evento = buscar(id);

        EventoDTO.EventoDetalle dto = new EventoDTO.EventoDetalle();
        dto.setId(evento.getId());
        dto.setNombre(evento.getNombre());
        dto.setDescripcion(evento.getDescripcion());
        dto.setFecha(evento.getFecha());
        dto.setEstado(evento.getEstado().name());
        dto.setEstadioNombre(evento.getEstadio().getNombre());
        dto.setEstadioCiudad(evento.getEstadio().getCiudad());
        dto.setEstadioDireccion(evento.getEstadio().getDireccion());
        dto.setComoLlegarUrl(enlaces.comoLlegarUrl(evento.getEstadio()));

        List<EventoDTO.EventoDetalle.ZonaInfo> zonas = eventoZonaRepository
                .findByEventoId(id)
                .stream()
                .map(ez -> {
                    EventoDTO.EventoDetalle.ZonaInfo zona = new EventoDTO.EventoDetalle.ZonaInfo();
                    zona.setId(ez.getId());
                    zona.setZonaId(ez.getZona().getId());
                    zona.setZonaNombre(ez.getZona().getNombre());
                    zona.setPrecio(ez.getPrecio().doubleValue());
                    zona.setCapacidadDisponible(ez.getCapacidadDisponible());
                    Zona.Ubicacion ubicacion = ez.getZona().getUbicacion();
                    zona.setUbicacion(ubicacion == null ? null : ubicacion.name());
                    zona.setEsGeneral(!ez.getZona().getNombre().toLowerCase().contains("vip") &&
                                    !ez.getZona().getNombre().toLowerCase().contains("palco"));
                    return zona;
                })
                .toList();

        dto.setZonas(zonas);
        return dto;
    }

    public EventoDTO.EventoDetalle crearEvento(EventoDTO.EventoCreateRequest request) {
        if (request.getEstadioId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falta el estadio");
        }
        if (request.getZonaPrecios() == null || request.getZonaPrecios().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El evento necesita al menos una zona");
        }
        Estadio estadio = estadioRepository.findById(request.getEstadioId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Estadio no encontrado"));

        Evento evento = new Evento();
        evento.setNombre(request.getNombre());
        evento.setDescripcion(request.getDescripcion());
        evento.setFecha(request.getFecha());
        evento.setEstadio(estadio);
        evento.setEstado(Evento.Estado.ACTIVO);
        evento = eventoRepository.save(evento);

        for (EventoDTO.EventoCreateRequest.ZonaPrecios zp : request.getZonaPrecios()) {
            Zona zona = zonaRepository.findById(zp.getZonaId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Zona no encontrada"));
            if (!zona.getEstadio().getId().equals(estadio.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La zona no pertenece al estadio");
            }
            EventoZona eventoZona = new EventoZona();
            eventoZona.setEvento(evento);
            eventoZona.setZona(zona);
            eventoZona.setPrecio(BigDecimal.valueOf(zp.getPrecio()));
            eventoZona.setCapacidadDisponible(zp.getCapacidadDisponible());
            eventoZonaRepository.save(eventoZona);
        }

        return getEventoById(evento.getId());
    }

    @Transactional
    public EventoDTO.EventoDetalle actualizarEvento(Long id, EventoDTO.EventoUpdateRequest request) {
        Evento evento = buscar(id);
        Evento.Estado estadoAnterior = evento.getEstado();
        LocalDateTime fechaAnterior = evento.getFecha();

        if (request.getNombre() != null) evento.setNombre(request.getNombre());
        if (request.getDescripcion() != null) evento.setDescripcion(request.getDescripcion());
        if (request.getFecha() != null) evento.setFecha(request.getFecha());
        if (request.getEstado() != null) {
            try {
                evento.setEstado(Evento.Estado.valueOf(request.getEstado()));
            } catch (IllegalArgumentException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estado inválido: " + request.getEstado());
            }
        }

        eventoRepository.save(evento);
        avisarCambios(evento, estadoAnterior, fechaAnterior);
        return getEventoById(evento.getId());
    }

    @Transactional
    public void eliminarEvento(Long id) {
        Evento evento = buscar(id);
        Evento.Estado estadoAnterior = evento.getEstado();
        evento.setEstado(Evento.Estado.CANCELADO);
        eventoRepository.save(evento);
        avisarCambios(evento, estadoAnterior, evento.getFecha());
    }

    /** Avisa a quienes tienen entradas si el evento se canceló, se postergó, se reactivó o cambió de fecha. */
    private void avisarCambios(Evento evento, Evento.Estado estadoAnterior, LocalDateTime fechaAnterior) {
        String nombre = evento.getNombre();
        Evento.Estado estado = evento.getEstado();

        if (estado != estadoAnterior) {
            switch (estado) {
                case CANCELADO -> notificacionService.notificarTitulares(evento, Notificacion.Tipo.EVENTO_CANCELADO,
                        "El evento " + nombre + " fue cancelado y tus entradas quedaron sin efecto.");
                case POSTERGADO -> notificacionService.notificarTitulares(evento, Notificacion.Tipo.EVENTO_POSTERGADO,
                        "El evento " + nombre + " fue postergado. Tus entradas siguen siendo válidas para la nueva fecha.");
                case ACTIVO -> {
                    if (estadoAnterior == Evento.Estado.CANCELADO || estadoAnterior == Evento.Estado.POSTERGADO) {
                        notificacionService.notificarTitulares(evento, Notificacion.Tipo.EVENTO_REACTIVADO,
                                "El evento " + nombre + " vuelve a estar confirmado para el "
                                        + FECHA_AVISO.format(evento.getFecha()) + ".");
                        return; // ya incluye la fecha, no hace falta otro aviso
                    }
                }
                default -> { }
            }
        }

        if (!evento.getFecha().equals(fechaAnterior) && estado != Evento.Estado.CANCELADO) {
            notificacionService.notificarTitulares(evento, Notificacion.Tipo.EVENTO_REPROGRAMADO,
                    "Cambió la fecha de " + nombre + ": ahora es el " + FECHA_AVISO.format(evento.getFecha()) + ".");
        }
    }
}

