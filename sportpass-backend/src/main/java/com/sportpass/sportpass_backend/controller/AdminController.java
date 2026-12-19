package com.sportpass.sportpass_backend.controller;

import com.sportpass.sportpass_backend.dto.AuthDTO;
import com.sportpass.sportpass_backend.dto.CompraDTO;
import com.sportpass.sportpass_backend.dto.ControlDTO;
import com.sportpass.sportpass_backend.dto.EventoDTO;
import com.sportpass.sportpass_backend.repository.EstadioRepository;
import com.sportpass.sportpass_backend.repository.ZonaRepository;
import com.sportpass.sportpass_backend.service.AuthService;
import com.sportpass.sportpass_backend.service.CompraService;
import com.sportpass.sportpass_backend.service.EventoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Endpoints del panel de administración.
 * Protegidos dos veces: por la regla /api/admin/** de SecurityConfig y por @PreAuthorize.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final EventoService eventoService;
    private final CompraService compraService;
    private final AuthService authService;
    private final EstadioRepository estadioRepository;
    private final ZonaRepository zonaRepository;

    /** Todos los eventos (incluye pasados y cancelados), a diferencia del listado público. */
    @GetMapping("/eventos")
    public ResponseEntity<List<EventoDTO.EventoResumen>> listarEventos() {
        return ResponseEntity.ok(eventoService.listarTodosAdmin());
    }

    @PostMapping("/eventos")
    public ResponseEntity<EventoDTO.EventoDetalle> crearEvento(
            @RequestBody EventoDTO.EventoCreateRequest request) {
        return ResponseEntity.ok(eventoService.crearEvento(request));
    }

    @PutMapping("/eventos/{id}")
    public ResponseEntity<EventoDTO.EventoDetalle> actualizarEvento(
            @PathVariable Long id,
            @RequestBody EventoDTO.EventoUpdateRequest request) {
        return ResponseEntity.ok(eventoService.actualizarEvento(id, request));
    }

    @DeleteMapping("/eventos/{id}")
    public ResponseEntity<Void> eliminarEvento(@PathVariable Long id) {
        eventoService.eliminarEvento(id);
        return ResponseEntity.ok().build();
    }

    // Se devuelven DTOs y no las entidades: Zona -> Estadio -> zonas -> ... generaba JSON infinito.
    public record EstadioResumen(Long id, String nombre, String ciudad, String direccion) {}
    public record ZonaResumen(Long id, String nombre, Integer capacidad) {}

    @GetMapping("/estadios")
    public ResponseEntity<List<EstadioResumen>> getEstadios() {
        return ResponseEntity.ok(estadioRepository.findAll().stream()
                .map(e -> new EstadioResumen(e.getId(), e.getNombre(), e.getCiudad(), e.getDireccion()))
                .toList());
    }

    @GetMapping("/estadios/{id}/zonas")
    public ResponseEntity<List<ZonaResumen>> getZonasPorEstadio(@PathVariable Long id) {
        return ResponseEntity.ok(zonaRepository.findByEstadioId(id).stream()
                .map(z -> new ZonaResumen(z.getId(), z.getNombre(), z.getCapacidad()))
                .toList());
    }

    @GetMapping("/compras")
    public ResponseEntity<List<CompraDTO.CompraAdminResumen>> listarCompras() {
        return ResponseEntity.ok(compraService.listarComprasAdmin());
    }

    @PutMapping("/usuarios/{id}/rol")
    public ResponseEntity<AuthDTO.UsuarioAdminResumen> cambiarRol(
            @PathVariable Long id,
            @RequestBody ControlDTO.CambiarRolRequest request,
            Authentication auth) {
        return ResponseEntity.ok(authService.cambiarRol(id, request.rol(), auth.getName()));
    }

    @GetMapping("/usuarios")
    public ResponseEntity<List<AuthDTO.UsuarioAdminResumen>> listarUsuarios() {
        return ResponseEntity.ok(authService.listarUsuariosAdmin());
    }
}
