package com.sportpass.sportpass_backend.repository;

import com.sportpass.sportpass_backend.model.EventoZona;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EventoZonaRepository extends JpaRepository<EventoZona, Long> {
    List<EventoZona> findByEventoId(Long eventoId);

    /**
     * SELECT ... FOR UPDATE: bloquea la fila hasta que termine la transacción.
     * Así dos compras simultáneas de la misma zona se procesan una detrás de la otra
     * y no se puede vender más capacidad (ni el mismo asiento) dos veces.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ez from EventoZona ez where ez.id = :id")
    Optional<EventoZona> findByIdForUpdate(@Param("id") Long id);
}
