package com.sportpass.sportpass_backend.controller;

import com.sportpass.sportpass_backend.dto.ControlDTO;
import com.sportpass.sportpass_backend.service.ControlService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Control de ingreso al estadio. Solo STAFF y ADMIN
 * (protegido en SecurityConfig por /api/control/** y acá con @PreAuthorize).
 */
@RestController
@RequestMapping("/api/control")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class ControlController {

    private final ControlService controlService;

    @GetMapping("/eventos")
    public ResponseEntity<List<ControlDTO.EventoControl>> eventos() {
        return ResponseEntity.ok(controlService.eventosParaControlar());
    }

    @GetMapping("/eventos/{id}/contador")
    public ResponseEntity<ControlDTO.Contador> contador(@PathVariable Long id) {
        return ResponseEntity.ok(controlService.contador(id));
    }

    /**
     * Valida el código de una entrada y, si corresponde, registra el ingreso.
     * Siempre responde 200 con el resultado (válida, ya usada, otro evento, etc.),
     * salvo datos faltantes (400).
     */
    @PostMapping("/validar")
    public ResponseEntity<ControlDTO.Validacion> validar(@RequestBody ControlDTO.ValidarRequest request,
                                                         Authentication auth) {
        return ResponseEntity.ok(controlService.validar(request, auth.getName()));
    }
}
