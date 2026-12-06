package com.sportpass.sportpass_backend.dto;

import java.time.LocalDateTime;
import lombok.Data;

public class AuthDTO {

    @Data
    public static class LoginRequest {
        private String email;
        private String password;
    }

    @Data
    public static class RegisterRequest {
        private String email;
        private String password;
        private String nombre;
    }

    @Data
    public static class AuthResponse {
        private String token;
        private String email;
        private String nombre;
        private String rol;

        public AuthResponse(String token, String email, String nombre, String rol) {
            this.token = token;
            this.email = email;
            this.nombre = nombre;
            this.rol = rol;
        }
    }

    @Data
    public static class UserInfoResponse {
        private String email;
        private String nombre;
        private String rol;

        public UserInfoResponse(String email, String nombre, String rol) {
            this.email = email;
            this.nombre = nombre;
            this.rol = rol;
        }
    }

    /** Listado de usuarios para panel admin (GET /api/admin/usuarios). */
    @Data
    public static class UsuarioAdminResumen {
        private Long id;
        private String email;
        private String nombre;
        private String rol;
        private LocalDateTime createdAt;
        private Long comprasAprobadas;
    }
}