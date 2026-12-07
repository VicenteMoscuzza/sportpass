package com.sportpass.sportpass_backend.dto;

import java.time.LocalDateTime;

public class NotificacionDTO {

    public record Item(Long id, String tipo, String mensaje, String link, boolean leida, LocalDateTime fecha) {}

    /** Últimas notificaciones + cuántas hay sin leer en total (no solo entre las devueltas). */
    public record Listado(java.util.List<Item> items, long noLeidas) {}
}
