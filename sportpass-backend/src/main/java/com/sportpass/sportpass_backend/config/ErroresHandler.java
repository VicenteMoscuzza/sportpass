package com.sportpass.sportpass_backend.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Todas las respuestas de error de la API tienen la misma forma: {"status": 409, "message": "..."}.
 *
 * Solo se muestra el texto de los errores que el código lanza a propósito (ResponseStatusException),
 * pensados para el usuario ("Ya existe una cuenta con ese email", etc.). Cualquier otra excepción
 * responde un mensaje genérico: nunca salen al cliente nombres de clases, SQL, nombres de
 * restricciones de la base ni stack traces. El detalle queda en el log del servidor.
 */
@Slf4j
@RestControllerAdvice
public class ErroresHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> manejar(ResponseStatusException e) {
        String mensaje = e.getReason() != null ? e.getReason() : mensajeGenerico(e.getStatusCode());
        return responder(e.getStatusCode(), mensaje);
    }

    /** Login con email o contraseña incorrectos. Mismo mensaje en los dos casos: no revela qué cuentas existen. */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> noAutenticado(AuthenticationException e) {
        return responder(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos");
    }

    /** @PreAuthorize rechazado. Sin este handler lo atraparía el genérico y respondería 500. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> sinPermiso(AccessDeniedException e) {
        return responder(HttpStatus.FORBIDDEN, "No tenés permiso para hacer esto");
    }

    /** Restricción de la base (único, foreign key...). El mensaje original incluye SQL: no se muestra. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> conflicto(DataIntegrityViolationException e) {
        log.warn("Restricción de la base violada: {}", e.getMostSpecificCause().getMessage());
        return responder(HttpStatus.CONFLICT, "No se pudo guardar porque entra en conflicto con datos existentes");
    }

    /** JSON mal formado o con tipos que no corresponden. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> cuerpoInvalido(HttpMessageNotReadableException e) {
        return responder(HttpStatus.BAD_REQUEST, "Los datos enviados no tienen el formato esperado");
    }

    /** Ej.: /api/eventos/abc cuando se espera un número, o falta un parámetro obligatorio. */
    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, Object>> parametroInvalido(Exception e) {
        return responder(HttpStatus.BAD_REQUEST, "Falta un parámetro o tiene un valor inválido");
    }

    /**
     * Todo lo demás. Las excepciones propias de Spring MVC (404 de ruta, 405 de método, 415...)
     * conservan su código; el resto es un error nuestro: 500 con mensaje genérico y el detalle al log.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> inesperado(Exception e) {
        if (e instanceof ErrorResponse er) {
            return responder(er.getStatusCode(), mensajeGenerico(er.getStatusCode()));
        }
        log.error("Error no controlado", e);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, mensajeGenerico(HttpStatus.INTERNAL_SERVER_ERROR));
    }

    private static String mensajeGenerico(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "La solicitud no es válida";
            case 401 -> "Tenés que iniciar sesión";
            case 403 -> "No tenés permiso para hacer esto";
            case 404 -> "No encontramos lo que buscabas";
            case 405 -> "Operación no permitida";
            case 409 -> "Conflicto con datos existentes";
            case 415 -> "Formato de datos no soportado";
            default -> status.is5xxServerError()
                    ? "Ocurrió un error inesperado. Probá de nuevo en un rato."
                    : "No se pudo completar la solicitud";
        };
    }

    private static ResponseEntity<Map<String, Object>> responder(HttpStatusCode status, String mensaje) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("status", status.value());
        cuerpo.put("message", mensaje);
        return ResponseEntity.status(status).body(cuerpo);
    }
}
