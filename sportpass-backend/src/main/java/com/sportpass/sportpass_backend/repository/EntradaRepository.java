package com.sportpass.sportpass_backend.repository;

import com.sportpass.sportpass_backend.model.Compra;
import com.sportpass.sportpass_backend.model.Entrada;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface EntradaRepository extends JpaRepository<Entrada, Long> {
    List<Entrada> findByCompraId(Long compraId);

    /** Un asiento está ocupado si tiene una entrada de una compra pendiente (reservada) o aprobada. */
    boolean existsByAsientoIdAndEventoZonaEventoIdAndCompraEstadoIn(
            Long asientoId, Long eventoId, Collection<Compra.Estado> estados);
}
