package com.sportpass.sportpass_backend.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/** Link de un solo uso para restablecer la contraseña. Solo se guarda el hash del token. */
@Data
@Entity
@Table(name = "password_reset_tokens")
public class PasswordResetToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @Column(name = "expira_en", nullable = false)
    private LocalDateTime expiraEn;

    @Column(name = "usado_en")
    private LocalDateTime usadoEn;

    @PrePersist
    public void prePersist() {
        if (creadoEn == null) creadoEn = LocalDateTime.now();
    }

    public boolean esValido(LocalDateTime ahora) {
        return usadoEn == null && ahora.isBefore(expiraEn);
    }
}
