package com.sportpass.sportpass_backend.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "notificaciones")
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private String mensaje;

    private Boolean leida = false;

    @Enumerated(EnumType.STRING)
    private Tipo tipo;

    /** Ruta del frontend a la que lleva la notificación (ej. /mis-entradas). */
    private String link;

    private LocalDateTime fecha;

    @PrePersist
    public void prePersist() {
        fecha = LocalDateTime.now();
    }

    public enum Tipo {
        COMPRA_APROBADA, PAGO_RECHAZADO, RESERVA_VENCIDA,
        EVENTO_CANCELADO, EVENTO_POSTERGADO, EVENTO_REACTIVADO, EVENTO_REPROGRAMADO
    }
}