package com.sportpass.sportpass_backend.controller;

import com.sportpass.sportpass_backend.dto.CompraDTO;
import com.sportpass.sportpass_backend.service.PagoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * Compras del usuario logueado. No hay ningún endpoint que cree una compra aprobada:
 * solo se aprueba cuando Mercado Pago confirma el pago (ver PagoService).
 */
@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {

    private final PagoService pagoService;

    /** Reserva el lugar y devuelve la URL de pago de Mercado Pago. */
    @PostMapping("/iniciar-pago")
    public ResponseEntity<CompraDTO.PagoResponse> iniciarPago(
            @RequestBody CompraDTO.PagoRequest request, Authentication auth) {
        return ResponseEntity.ok(pagoService.iniciarPago(request, auth.getName()));
    }

    /**
     * Estado de una compra propia. Si viene paymentId (lo agrega Mercado Pago al volver),
     * se consulta ese pago a la API de Mercado Pago antes de responder.
     */
    @GetMapping("/{id}")
    public ResponseEntity<CompraDTO.CompraResponse> verificar(
            @PathVariable Long id,
            @RequestParam(required = false) Long paymentId,
            Authentication auth) {
        return ResponseEntity.ok(pagoService.verificarPago(id, paymentId, auth.getName()));
    }
}
