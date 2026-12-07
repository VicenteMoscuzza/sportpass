package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.dto.PerfilDTO;
import com.sportpass.sportpass_backend.model.Compra;
import com.sportpass.sportpass_backend.model.Usuario;
import com.sportpass.sportpass_backend.repository.CompraRepository;
import com.sportpass.sportpass_backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Datos de la cuenta del usuario logueado. El email no se puede cambiar:
 * identifica al usuario en el token de sesión.
 */
@Service
@RequiredArgsConstructor
public class PerfilService {

    public static final int NOMBRE_MAX = 100;
    public static final int PASSWORD_MIN = 6;

    private final UsuarioRepository usuarioRepository;
    private final CompraRepository compraRepository;
    private final CompraService compraService;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public PerfilDTO.Perfil obtener(String email) {
        return toPerfil(buscar(email));
    }

    @Transactional
    public PerfilDTO.Perfil actualizar(String email, PerfilDTO.ActualizarRequest request) {
        String nombre = request.nombre() == null ? "" : request.nombre().trim();
        if (nombre.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre no puede estar vacío");
        }
        if (nombre.length() > NOMBRE_MAX) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El nombre puede tener hasta " + NOMBRE_MAX + " caracteres");
        }
        Usuario usuario = buscar(email);
        usuario.setNombre(nombre);
        return toPerfil(usuario);
    }

    @Transactional
    public void cambiarPassword(String email, PerfilDTO.CambiarPasswordRequest request) {
        Usuario usuario = buscar(email);
        if (request.actual() == null || !passwordEncoder.matches(request.actual(), usuario.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual no es correcta");
        }
        String nueva = request.nueva() == null ? "" : request.nueva();
        if (nueva.length() < PASSWORD_MIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La nueva contraseña debe tener al menos " + PASSWORD_MIN + " caracteres");
        }
        if (passwordEncoder.matches(nueva, usuario.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La nueva contraseña tiene que ser distinta de la actual");
        }
        usuario.setPassword(passwordEncoder.encode(nueva));
    }

    private Usuario buscar(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));
    }

    private PerfilDTO.Perfil toPerfil(Usuario u) {
        return new PerfilDTO.Perfil(
                u.getNombre(),
                u.getEmail(),
                u.getRol().name(),
                u.getCreatedAt(),
                compraRepository.countByUsuarioIdAndEstado(u.getId(), Compra.Estado.APROBADA),
                compraService.contarEntradasProximas(u.getEmail()));
    }
}
