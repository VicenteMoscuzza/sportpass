package com.sportpass.sportpass_backend.model;

import jakarta.persistence.*;
import lombok.Data;
import java.util.List;

@Data
@Entity
@Table(name = "zonas")
public class Zona {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre; // VIP, Platea, Popular

    private Integer capacidad;

    /** Posición en el estadio, para el mapa de compra. Null = la zona no se dibuja en el mapa. */
    @Enumerated(EnumType.STRING)
    private Ubicacion ubicacion;

    @ManyToOne
    @JoinColumn(name = "estadio_id", nullable = false)
    private Estadio estadio;

    @OneToMany(mappedBy = "zona", cascade = CascadeType.ALL)
    private List<Asiento> asientos;

    /** La cancha se dibuja vertical: los arcos quedan al norte y al sur. */
    public enum Ubicacion {
        NORTE, SUR, CABECERAS, OESTE, ESTE, PALCOS
    }
}