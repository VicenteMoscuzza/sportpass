package com.sportpass.sportpass_backend.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

public class CompraDTO {

    @Data
    public static class CompraResponse {
        private Long id;
        private String estado;
        private Double total;
        private List<EntradaInfo> entradas;

        @Data
        public static class EntradaInfo {
            private Long id;
            private String zonaNombre;
            private String fila;
            private Integer numero;
            private String codigoQr;
            /** Cuándo se usó en la puerta del estadio (null = todavía no). */
            private java.time.LocalDateTime ingresadaEn;
        }
    }

    /**
     * Una compra del usuario logueado, para "Mis entradas" (GET /api/compras/mias).
     * Las entradas (con su código) solo vienen si la compra está APROBADA.
     */
    @Data
    public static class CompraUsuarioResumen {
        private Long id;
        private String estado;
        private LocalDateTime fecha;
        private Double total;
        /** Solo para PENDIENTE: cuándo se libera el lugar si no se paga. */
        private LocalDateTime reservaVence;
        /** Solo para PENDIENTE con el link de pago todavía vigente: a dónde ir para terminar de pagar. */
        private String checkoutUrl;
        /** Hasta cuándo sirve checkoutUrl (vence antes que la reserva). */
        private LocalDateTime pagoVence;
        private Integer cantidad;
        private Long eventoId;
        private String eventoNombre;
        private LocalDateTime eventoFecha;
        private String eventoEstado;
        private String estadioNombre;
        private String estadioDireccion;
        private String estadioCiudad;
        private String zonaNombre;
        /** Solo para compras APROBADA. */
        private String googleCalendarUrl;
        private String comoLlegarUrl;
        private List<CompraResponse.EntradaInfo> entradas;
    }

    @Data
    public static class PagoRequest {
        private Long eventoZonaId;
        private Long asientoId; // null si es entrada general
        private Integer cantidad;
    }

    @Data  
    public static class PagoResponse {
        private String checkoutUrl;
        private String preferenceId;
    }

    /** Compra + entradas para panel admin (GET /api/admin/compras). */
    @Data
    public static class CompraAdminResumen {
        private Long id;
        private String usuarioEmail;
        private String usuarioNombre;
        private LocalDateTime fecha;
        private String estado;
        private Double total;
        private List<EntradaAdminResumen> entradas;
    }

    @Data
    public static class EntradaAdminResumen {
        private Long id;
        private String eventoNombre;
        private String zonaNombre;
        private String fila;
        private Integer numero;
        private String codigoQr;
    }
}