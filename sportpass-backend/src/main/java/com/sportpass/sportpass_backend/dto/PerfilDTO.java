package com.sportpass.sportpass_backend.dto;

import java.time.LocalDateTime;

public class PerfilDTO {

    public record Perfil(String nombre, String email, String rol, LocalDateTime createdAt,
                         long comprasAprobadas, long entradasProximas) {}

    public record ActualizarRequest(String nombre) {}

    public record CambiarPasswordRequest(String actual, String nueva) {}
}
