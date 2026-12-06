package com.sportpass.sportpass_backend.repository;

import com.sportpass.sportpass_backend.model.Compra;
import com.sportpass.sportpass_backend.model.Entrada;
import com.sportpass.sportpass_backend.model.Evento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface EntradaRepository extends JpaRepository<Entrada, Long> {
    List<Entrada> findByCompraId(Long compraId);

    /** Un asiento está ocupado si tiene una entrada de una compra pendiente (reservada) o aprobada. */
    boolean existsByAsientoIdAndEventoZonaEventoIdAndCompraEstadoIn(
            Long asientoId, Long eventoId, Collection<Compra.Estado> estados);

    long countByEventoZonaEventoIdAndCompraEstado(Long eventoId, Compra.Estado estado);

    /** Entradas de un usuario con compra en cierto estado, para eventos posteriores a una fecha y no excluidos. */
    @Query("""
            select count(e) from Entrada e
            where e.compra.usuario.email = :email
              and e.compra.estado = :estadoCompra
              and e.eventoZona.evento.fecha > :desde
              and e.eventoZona.evento.estado <> :eventoExcluido
            """)
    long contarEntradasDeEventosFuturos(@Param("email") String email,
                                        @Param("estadoCompra") Compra.Estado estadoCompra,
                                        @Param("desde") LocalDateTime desde,
                                        @Param("eventoExcluido") Evento.Estado eventoExcluido);
}
