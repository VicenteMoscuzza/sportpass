package com.sportpass.sportpass_backend.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Data
@Entity
@Table(name = "compras")
public class Compra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDateTime fecha;

    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    private Estado estado;

    private String mercadoPagoId;

    /** Link de pago de Mercado Pago, para retomar el pago mientras la compra está PENDIENTE. */
    private String checkoutUrl;

    @OneToMany(mappedBy = "compra", cascade = CascadeType.ALL)
    private List<Entrada> entradas;

    @PrePersist
    public void prePersist() {
        fecha = LocalDateTime.now();
    }

    public enum Estado {
        /** Reserva creada, esperando el pago en Mercado Pago. Ocupa lugar. */
        PENDIENTE,
        /** Pago verificado contra la API de Mercado Pago. */
        APROBADA,
        /** Pago rechazado o cancelado. El lugar se liberó. */
        RECHAZADA,
        /** No se pagó a tiempo. El lugar se liberó. */
        EXPIRADA
    }

    /** Estados en los que las entradas de la compra ocupan su lugar. */
    public static final Set<Estado> ESTADOS_QUE_OCUPAN = Set.of(Estado.PENDIENTE, Estado.APROBADA);
}