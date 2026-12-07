package com.sportpass.sportpass_backend.config;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Devuelve el mensaje de los errores que el código lanza a propósito (ResponseStatusException),
 * para que el frontend pueda mostrarlo ("La contraseña actual no es correcta", etc.).
 * El resto de las excepciones siguen el manejo por defecto de Spring, que no expone su mensaje.
 */
@RestControllerAdvice
public class ErroresHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> manejar(ResponseStatusException e) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("status", e.getStatusCode().value());
        cuerpo.put("message", e.getReason());
        return ResponseEntity.status(e.getStatusCode()).body(cuerpo);
    }
}
