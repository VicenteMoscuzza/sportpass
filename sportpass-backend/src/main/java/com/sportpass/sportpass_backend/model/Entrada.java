package com.sportpass.sportpass_backend.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "entradas")
public class Entrada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "compra_id", nullable = false)
    private Compra compra;

    @ManyToOne
    @JoinColumn(name = "asiento_id", nullable = false)
    private Asiento asiento;

    @ManyToOne
    @JoinColumn(name = "evento_zona_id", nullable = false)
    private EventoZona eventoZona;

    private String codigoQr;

    /** Cuándo se validó en la puerta del estadio. Null = todavía no ingresó. */
    @Column(name = "ingresada_en")
    private LocalDateTime ingresadaEn;

    /** Quién la validó (STAFF o ADMIN). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ingresada_por")
    private Usuario ingresadaPor;
}