package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.dto.AuthDTO;
import com.sportpass.sportpass_backend.model.Compra;
import com.sportpass.sportpass_backend.model.Usuario;
import com.sportpass.sportpass_backend.repository.CompraRepository;
import com.sportpass.sportpass_backend.repository.UsuarioRepository;
import com.sportpass.sportpass_backend.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.data.domain.Sort;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;
    private final EmailService emailService;
    private final CompraRepository compraRepository;

    /** Formato básico: algo@algo.algo, sin espacios. La verificación real sería mandar un mail. */
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final int EMAIL_MAX = 255;
    private static final int NOMBRE_MAX = 100;

    /** Los emails se guardan y se buscan en minúsculas: "Ana@Mail.com" y "ana@mail.com" son la misma cuenta. */
    public static String normalizarEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public AuthDTO.AuthResponse register(AuthDTO.RegisterRequest request) {
        String email = normalizarEmail(request.getEmail());
        String nombre = request.getNombre() == null ? "" : request.getNombre().trim();
        String password = request.getPassword() == null ? "" : request.getPassword();

        if (email.length() > EMAIL_MAX || !EMAIL.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresá un email válido");
        }
        if (nombre.isEmpty() || nombre.length() > NOMBRE_MAX) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El nombre es obligatorio (hasta " + NOMBRE_MAX + " caracteres)");
        }
        if (password.length() < PerfilService.PASSWORD_MIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La contraseña debe tener al menos " + PerfilService.PASSWORD_MIN + " caracteres");
        }
        if (usuarioRepository.existsByEmail(email)) {
            throw emailEnUso();
        }

        Usuario usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setNombre(nombre);
        usuario.setRol(Usuario.Rol.USER);

        try {
            usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            // Dos registros con el mismo email al mismo tiempo: los dos pasaron el existsByEmail,
            // pero el índice único de la base deja entrar a uno solo.
            throw emailEnUso();
        }

        emailService.enviarBienvenida(usuario.getEmail(), usuario.getNombre());

        String token = jwtUtil.generateToken(usuario.getEmail(), usuario.getRol().name());
        return new AuthDTO.AuthResponse(token, usuario.getEmail(), usuario.getNombre(), usuario.getRol().name());
    }

    private static ResponseStatusException emailEnUso() {
        return new ResponseStatusException(HttpStatus.CONFLICT,
                "Ya existe una cuenta con ese email. Iniciá sesión o recuperá tu contraseña.");
    }

    /** Email o contraseña incorrectos: BadCredentialsException, que ErroresHandler convierte en 401. */
    public AuthDTO.AuthResponse login(AuthDTO.LoginRequest request) {
        String email = normalizarEmail(request.getEmail());
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.getPassword())
        );

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Usuario no encontrado"));

        String token = jwtUtil.generateToken(usuario.getEmail(), usuario.getRol().name());
        return new AuthDTO.AuthResponse(token, usuario.getEmail(), usuario.getNombre(), usuario.getRol().name());
    }

    @Transactional(readOnly = true)
    public List<AuthDTO.UsuarioAdminResumen> listarUsuariosAdmin() {
        return usuarioRepository.findAll(Sort.by("email")).stream()
                .map(this::toUsuarioAdminResumen)
                .toList();
    }

    /**
     * Admin: cambia el rol de un usuario (USER, STAFF o ADMIN).
     * No se puede cambiar el propio rol: así siempre queda al menos un admin (quien hace el cambio).
     * El cambio rige en la próxima request del usuario (el rol se lee de la base en cada una).
     */
    @Transactional
    public AuthDTO.UsuarioAdminResumen cambiarRol(Long usuarioId, String rol, String emailAdmin) {
        Usuario.Rol nuevo;
        try {
            nuevo = Usuario.Rol.valueOf(rol == null ? "" : rol.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Rol inválido: " + rol);
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        if (usuario.getEmail().equals(emailAdmin)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "No podés cambiar tu propio rol");
        }
        usuario.setRol(nuevo);
        return toUsuarioAdminResumen(usuario);
    }

    private AuthDTO.UsuarioAdminResumen toUsuarioAdminResumen(Usuario u) {
        AuthDTO.UsuarioAdminResumen dto = new AuthDTO.UsuarioAdminResumen();
        dto.setId(u.getId());
        dto.setEmail(u.getEmail());
        dto.setNombre(u.getNombre());
        dto.setRol(u.getRol().name());
        dto.setCreatedAt(u.getCreatedAt());
        dto.setComprasAprobadas(compraRepository.countByUsuarioIdAndEstado(u.getId(), Compra.Estado.APROBADA));
        return dto;
    }
}