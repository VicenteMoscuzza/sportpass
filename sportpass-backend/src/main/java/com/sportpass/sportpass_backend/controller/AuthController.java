package com.sportpass.sportpass_backend.controller;

import com.sportpass.sportpass_backend.dto.AuthDTO;
import com.sportpass.sportpass_backend.service.AuthService;
import com.sportpass.sportpass_backend.security.JwtCookie;
import com.sportpass.sportpass_backend.service.PasswordResetService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.context.SecurityContextHolder;
import com.sportpass.sportpass_backend.repository.UsuarioRepository;
import com.sportpass.sportpass_backend.model.Usuario;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UsuarioRepository usuarioRepository;
    private final PasswordResetService passwordResetService;
    private final JwtCookie jwtCookie;

    public record RecuperarRequest(String email) {}
    public record RestablecerRequest(String token, String nueva) {}

    /** "Olvidé mi contraseña": siempre responde lo mismo, exista o no la cuenta. */
    @PostMapping("/recuperar")
    public ResponseEntity<Void> recuperar(@RequestBody RecuperarRequest request) {
        passwordResetService.solicitar(request.email());
        return ResponseEntity.noContent().build();
    }

    /** 204 si el link sirve; 400 si no existe, ya se usó o venció. */
    @GetMapping("/restablecer/validar")
    public ResponseEntity<Void> validarLink(@RequestParam String token) {
        passwordResetService.validar(token);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/restablecer")
    public ResponseEntity<Void> restablecer(@RequestBody RestablecerRequest request) {
        passwordResetService.restablecer(request.token(), request.nueva());
        return ResponseEntity.noContent().build();
    }
    
    @PostMapping("/register")
    public ResponseEntity<AuthDTO.UserInfoResponse> register(
            @RequestBody AuthDTO.RegisterRequest request,
            HttpServletResponse response) {
        AuthDTO.AuthResponse auth = authService.register(request);
        jwtCookie.escribir(response, auth.getToken());
        return ResponseEntity.ok(new AuthDTO.UserInfoResponse(auth.getEmail(), auth.getNombre(), auth.getRol()));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDTO.UserInfoResponse> login(
            @RequestBody AuthDTO.LoginRequest request,
            HttpServletResponse response) {
        AuthDTO.AuthResponse auth = authService.login(request);
        jwtCookie.escribir(response, auth.getToken());
        return ResponseEntity.ok(new AuthDTO.UserInfoResponse(auth.getEmail(), auth.getNombre(), auth.getRol()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse response) {
        jwtCookie.borrar(response);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/me")
    public ResponseEntity<AuthDTO.UserInfoResponse> me() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La sesión ya no es válida"));
        return ResponseEntity.ok(new AuthDTO.UserInfoResponse(
                usuario.getEmail(),
                usuario.getNombre(),
                usuario.getRol().name()
        ));
    }
}