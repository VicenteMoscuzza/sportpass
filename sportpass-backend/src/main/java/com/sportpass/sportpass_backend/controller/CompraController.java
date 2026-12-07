package com.sportpass.sportpass_backend.controller;

import com.sportpass.sportpass_backend.dto.CompraDTO;
import com.sportpass.sportpass_backend.service.CompraService;
import com.sportpass.sportpass_backend.service.PagoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Compras del usuario logueado. No hay ningún endpoint que cree una compra aprobada:
 * solo se aprueba cuando Mercado Pago confirma el pago (ver PagoService).
 */
@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {

    private final PagoService pagoService;
    private final CompraService compraService;

    /** Todas las compras del usuario logueado, para "Mis entradas". */
    @GetMapping("/mias")
    public ResponseEntity<List<CompraDTO.CompraUsuarioResumen>> misCompras(Authentication auth) {
        return ResponseEntity.ok(compraService.listarDelUsuario(auth.getName()));
    }

    /** Archivo .ics para agregar el evento de una compra pagada a cualquier calendario. */
    @GetMapping(value = "/{id}/calendario.ics", produces = "text/calendar")
    public ResponseEntity<String> calendario(@PathVariable Long id, Authentication auth) {
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"sportpass-" + id + ".ics\"")
                .contentType(org.springframework.http.MediaType.parseMediaType("text/calendar; charset=UTF-8"))
                .body(compraService.calendarioIcs(id, auth.getName()));
    }

    /** Cantidad de entradas pagadas para eventos futuros (badge del navbar). */
    @GetMapping("/mias/proximas/count")
    public ResponseEntity<Map<String, Long>> contarProximas(Authentication auth) {
        return ResponseEntity.ok(Map.of("cantidad", compraService.contarEntradasProximas(auth.getName())));
    }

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
