package com.sportpass.sportpass_backend.dto;

import java.time.LocalDateTime;

/** Control de ingreso en la puerta del estadio. */
public class ControlDTO {

    public record EventoControl(Long id, String nombre, LocalDateTime fecha, String estado,
                                String estadioNombre, long vendidas, long ingresadas) {}

    public record Contador(long ingresadas, long vendidas) {}

    public record ValidarRequest(String codigo, Long eventoId) {}

    public enum Resultado {
        /** Puede ingresar: se acaba de marcar el ingreso. */
        VALIDA,
        /** La entrada ya se usó (se informa cuándo y quién la validó). */
        YA_INGRESADA,
        /** Es de otro evento (se informa cuál). */
        OTRO_EVENTO,
        /** La compra no está pagada (pendiente, rechazada o vencida). */
        NO_PAGADA,
        /** El evento de la entrada fue cancelado. */
        EVENTO_CANCELADO,
        /** No hay ninguna entrada con ese código. */
        INEXISTENTE
    }

    public record Validacion(
            Resultado resultado,
            String titulo,
            String detalle,
            String codigo,
            String zona,
            String lugar,
            String titular,
            LocalDateTime ingresadaEn,
            String ingresadaPor,
            Contador contador) {}

    public record CambiarRolRequest(String rol) {}
}
