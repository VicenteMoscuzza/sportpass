package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.dto.NotificacionDTO;
import com.sportpass.sportpass_backend.model.Compra;
import com.sportpass.sportpass_backend.model.Evento;
import com.sportpass.sportpass_backend.model.Notificacion;
import com.sportpass.sportpass_backend.model.Usuario;
import com.sportpass.sportpass_backend.repository.CompraRepository;
import com.sportpass.sportpass_backend.repository.NotificacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Notificaciones que el usuario ve en la campanita del header. */
@Service
@RequiredArgsConstructor
public class NotificacionService {

    public static final String LINK_MIS_ENTRADAS = "/mis-entradas";

    private final NotificacionRepository notificacionRepository;
    private final CompraRepository compraRepository;

    @Transactional
    public void crear(Usuario usuario, Notificacion.Tipo tipo, String mensaje, String link) {
        Notificacion n = new Notificacion();
        n.setUsuario(usuario);
        n.setTipo(tipo);
        n.setMensaje(mensaje);
        n.setLink(link);
        n.setLeida(false);
        notificacionRepository.save(n);
    }

    /** Avisa a todos los que tienen entradas pagadas para el evento. */
    @Transactional
    public void notificarTitulares(Evento evento, Notificacion.Tipo tipo, String mensaje) {
        List<Usuario> titulares = compraRepository.findTitularesDeEvento(evento.getId(), Compra.Estado.APROBADA);
        titulares.forEach(u -> crear(u, tipo, mensaje, LINK_MIS_ENTRADAS));
    }

    @Transactional(readOnly = true)
    public NotificacionDTO.Listado listar(String email) {
        List<NotificacionDTO.Item> items = notificacionRepository.findTop30ByUsuarioEmailOrderByFechaDescIdDesc(email)
                .stream()
                .map(n -> new NotificacionDTO.Item(
                        n.getId(),
                        n.getTipo() == null ? null : n.getTipo().name(),
                        n.getMensaje(),
                        n.getLink(),
                        Boolean.TRUE.equals(n.getLeida()),
                        n.getFecha()))
                .toList();
        return new NotificacionDTO.Listado(items, notificacionRepository.countByUsuarioEmailAndLeidaFalse(email));
    }

    @Transactional
    public void marcarLeida(Long id, String email) {
        Notificacion n = notificacionRepository.findByIdAndUsuarioEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notificación no encontrada"));
        n.setLeida(true);
    }

    @Transactional
    public void marcarTodasLeidas(String email) {
        notificacionRepository.marcarTodasLeidas(email);
    }
}
