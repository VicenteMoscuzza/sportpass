package com.sportpass.sportpass_backend.repository;

import com.sportpass.sportpass_backend.model.Compra;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CompraRepository extends JpaRepository<Compra, Long> {
    List<Compra> findByUsuarioId(Long usuarioId);

    List<Compra> findByUsuarioEmailOrderByFechaDesc(String email);

    long countByUsuarioIdAndEstado(Long usuarioId, Compra.Estado estado);

    /** Usuarios con entradas pagadas para un evento (a quienes avisar si el evento cambia). */
    @Query("""
            select distinct c.usuario from Compra c join c.entradas e
            where e.eventoZona.evento.id = :eventoId and c.estado = :estado
            """)
    List<com.sportpass.sportpass_backend.model.Usuario> findTitularesDeEvento(
            @Param("eventoId") Long eventoId, @Param("estado") Compra.Estado estado);

    List<Compra> findByEstadoAndFechaBefore(Compra.Estado estado, LocalDateTime fecha);

    /** Bloquea la compra para que el webhook y la verificación no la procesen a la vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Compra c where c.id = :id")
    Optional<Compra> findByIdForUpdate(@Param("id") Long id);
}
