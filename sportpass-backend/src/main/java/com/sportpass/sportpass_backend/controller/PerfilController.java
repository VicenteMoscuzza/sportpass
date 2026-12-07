package com.sportpass.sportpass_backend.controller;

import com.sportpass.sportpass_backend.dto.PerfilDTO;
import com.sportpass.sportpass_backend.service.PerfilService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Perfil del usuario logueado: ver datos, cambiar el nombre y la contraseña. */
@RestController
@RequestMapping("/api/perfil")
@RequiredArgsConstructor
public class PerfilController {

    private final PerfilService perfilService;

    @GetMapping
    public ResponseEntity<PerfilDTO.Perfil> obtener(Authentication auth) {
        return ResponseEntity.ok(perfilService.obtener(auth.getName()));
    }

    @PutMapping
    public ResponseEntity<PerfilDTO.Perfil> actualizar(@RequestBody PerfilDTO.ActualizarRequest request,
                                                       Authentication auth) {
        return ResponseEntity.ok(perfilService.actualizar(auth.getName(), request));
    }

    @PutMapping("/password")
    public ResponseEntity<Void> cambiarPassword(@RequestBody PerfilDTO.CambiarPasswordRequest request,
                                                Authentication auth) {
        perfilService.cambiarPassword(auth.getName(), request);
        return ResponseEntity.noContent().build();
    }
}
