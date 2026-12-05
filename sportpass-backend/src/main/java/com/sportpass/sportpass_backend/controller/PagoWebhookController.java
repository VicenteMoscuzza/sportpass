package com.sportpass.sportpass_backend.controller;

import com.sportpass.sportpass_backend.service.PagoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Notificaciones de Mercado Pago (webhooks e IPN).
 * Es público, pero no es peligroso: solo usamos el id del pago para consultarlo
 * a la API de Mercado Pago. Un aviso falso no puede aprobar nada.
 */
@Slf4j
@RestController
@RequestMapping("/api/pagos")
@RequiredArgsConstructor
public class PagoWebhookController {

    private final PagoService pagoService;

    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(
            @RequestParam Map<String, String> params,
            @RequestBody(required = false) Map<String, Object> body) {

        String tipo = primero(params.get("type"), params.get("topic"), body != null ? (String) body.get("type") : null);
        String id = primero(params.get("data.id"), params.get("id"), idDelBody(body));

        if (!"payment".equals(tipo) || id == null) {
            return ResponseEntity.ok().build(); // otros avisos (merchant_order, etc.) se ignoran
        }

        Long paymentId;
        try {
            paymentId = Long.parseLong(id);
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().build();
        }

        try {
            pagoService.procesarNotificacionDePago(paymentId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            // 500 => Mercado Pago reintenta la notificación más tarde.
            log.error("Error procesando webhook del pago {}", paymentId, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    private static String idDelBody(Map<String, Object> body) {
        if (body == null || !(body.get("data") instanceof Map<?, ?> data)) return null;
        Object id = data.get("id");
        return id != null ? String.valueOf(id) : null;
    }

    private static String primero(String... valores) {
        for (String v : valores) if (v != null && !v.isBlank()) return v;
        return null;
    }
}
