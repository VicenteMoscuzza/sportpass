package com.sportpass.sportpass_backend.repository;

import com.sportpass.sportpass_backend.model.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {
    List<Notificacion> findByUsuarioIdOrderByFechaDesc(Long usuarioId);
    List<Notificacion> findByUsuarioIdAndLeida(Long usuarioId, Boolean leida);

    List<Notificacion> findTop30ByUsuarioEmailOrderByFechaDescIdDesc(String email);

    long countByUsuarioEmailAndLeidaFalse(String email);

    Optional<Notificacion> findByIdAndUsuarioEmail(Long id, String email);

    @Modifying
    @Query("update Notificacion n set n.leida = true where n.usuario.email = :email and n.leida = false")
    int marcarTodasLeidas(@Param("email") String email);
}
