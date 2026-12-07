package com.sportpass.sportpass_backend.controller;

import com.sportpass.sportpass_backend.dto.NotificacionDTO;
import com.sportpass.sportpass_backend.service.NotificacionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Notificaciones del usuario logueado. */
@RestController
@RequestMapping("/api/notificaciones")
@RequiredArgsConstructor
public class NotificacionController {

    private final NotificacionService notificacionService;

    @GetMapping
    public ResponseEntity<NotificacionDTO.Listado> listar(Authentication auth) {
        return ResponseEntity.ok(notificacionService.listar(auth.getName()));
    }

    @PutMapping("/{id}/leida")
    public ResponseEntity<Void> marcarLeida(@PathVariable Long id, Authentication auth) {
        notificacionService.marcarLeida(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/leidas")
    public ResponseEntity<Void> marcarTodasLeidas(Authentication auth) {
        notificacionService.marcarTodasLeidas(auth.getName());
        return ResponseEntity.noContent().build();
    }
}
