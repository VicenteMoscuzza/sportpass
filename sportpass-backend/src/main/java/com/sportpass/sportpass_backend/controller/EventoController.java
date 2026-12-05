package com.sportpass.sportpass_backend.controller;

import com.sportpass.sportpass_backend.dto.EventoDTO;
import com.sportpass.sportpass_backend.service.EventoService;
import com.sportpass.sportpass_backend.service.AsientoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** Endpoints públicos (solo lectura). Las operaciones de admin están en AdminController. */
@RestController
@RequestMapping("/api/eventos")
@RequiredArgsConstructor
public class EventoController {

    private final EventoService eventoService;
    private final AsientoService asientoService;

    @GetMapping
    public ResponseEntity<List<EventoDTO.EventoResumen>> getProximosEventos() {
        return ResponseEntity.ok(eventoService.getProximosEventos());
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventoDTO.EventoDetalle> getEventoById(@PathVariable Long id) {
        return ResponseEntity.ok(eventoService.getEventoById(id));
    }

    @GetMapping("/{eventoId}/zonas/{zonaId}/asientos")
    public ResponseEntity<List<EventoDTO.AsientoInfo>> getAsientos(
            @PathVariable Long eventoId,
            @PathVariable Long zonaId) {
        return ResponseEntity.ok(asientoService.getAsientosPorZona(zonaId, eventoId));
    }
}
