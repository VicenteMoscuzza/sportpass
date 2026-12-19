package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.model.PasswordResetToken;
import com.sportpass.sportpass_backend.model.Usuario;
import com.sportpass.sportpass_backend.repository.PasswordResetTokenRepository;
import com.sportpass.sportpass_backend.repository.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * "Olvidé mi contraseña": manda por mail un link de un solo uso que vence a los 30 minutos.
 * - En la base se guarda el hash SHA-256 del token, nunca el token.
 * - La respuesta es la misma exista o no la cuenta, para no revelar qué emails están registrados.
 * - Un pedido por minuto por cuenta; pedir un link nuevo anula los anteriores.
 */
@Slf4j
@Service
public class PasswordResetService {

    public static final int MINUTOS_VALIDEZ = 30;
    private static final int SEGUNDOS_ENTRE_PEDIDOS = 60;
    private static final int BYTES_TOKEN = 32;

    private final PasswordResetTokenRepository tokenRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final EnlacesEvento enlaces;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(PasswordResetTokenRepository tokenRepository, UsuarioRepository usuarioRepository,
                                PasswordEncoder passwordEncoder, EmailService emailService, EnlacesEvento enlaces) {
        this.tokenRepository = tokenRepository;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.enlaces = enlaces;
    }

    /** Si el email tiene cuenta, le manda el link. No informa si la cuenta existe. */
    @Transactional
    public void solicitar(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresá tu email");
        }
        Optional<Usuario> encontrado = usuarioRepository.findByEmail(AuthService.normalizarEmail(email));
        if (encontrado.isEmpty()) {
            log.info("Pedido de recuperación para un email sin cuenta");
            return;
        }
        Usuario usuario = encontrado.get();
        LocalDateTime ahora = LocalDateTime.now();

        if (tokenRepository.existsByUsuarioIdAndCreadoEnAfter(usuario.getId(), ahora.minusSeconds(SEGUNDOS_ENTRE_PEDIDOS))) {
            log.info("Pedido de recuperación repetido para el usuario {}: se ignora", usuario.getId());
            return;
        }

        tokenRepository.anularPendientes(usuario.getId(), ahora);

        String token = generarToken();
        PasswordResetToken registro = new PasswordResetToken();
        registro.setUsuario(usuario);
        registro.setTokenHash(hash(token));
        registro.setCreadoEn(ahora);
        registro.setExpiraEn(ahora.plusMinutes(MINUTOS_VALIDEZ));
        tokenRepository.save(registro);

        String link = UriComponentsBuilder.fromUriString(enlaces.frontendUrl() + "/auth/restablecer")
                .queryParam("token", token)
                .toUriString();
        emailService.enviarRecuperacion(usuario.getEmail(), usuario.getNombre(), link, MINUTOS_VALIDEZ);
    }

    /** Para que la pantalla avise antes de completar el formulario si el link ya no sirve. */
    @Transactional(readOnly = true)
    public void validar(String token) {
        buscarValido(token);
    }

    @Transactional
    public void restablecer(String token, String nueva) {
        PasswordResetToken registro = buscarValido(token);
        if (nueva == null || nueva.length() < PerfilService.PASSWORD_MIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La nueva contraseña debe tener al menos " + PerfilService.PASSWORD_MIN + " caracteres");
        }

        Usuario usuario = registro.getUsuario();
        usuario.setPassword(passwordEncoder.encode(nueva));
        // Este link y cualquier otro pendiente quedan usados.
        tokenRepository.anularPendientes(usuario.getId(), LocalDateTime.now());

        emailService.enviarAvisoPasswordCambiada(usuario.getEmail(), usuario.getNombre());
        log.info("Contraseña restablecida para el usuario {}", usuario.getId());
    }

    /** Limpieza diaria de links vencidos hace más de un día. */
    @Scheduled(cron = "0 15 4 * * *")
    @Transactional
    public void limpiarVencidos() {
        int borrados = tokenRepository.borrarVencidosAntesDe(LocalDateTime.now().minusDays(1));
        if (borrados > 0) log.info("Se borraron {} links de recuperación vencidos", borrados);
    }

    private PasswordResetToken buscarValido(String token) {
        if (token == null || token.isBlank()) throw linkInvalido();
        return tokenRepository.findByTokenHash(hash(token.trim()))
                .filter(t -> t.esValido(LocalDateTime.now()))
                .orElseThrow(PasswordResetService::linkInvalido);
    }

    private static ResponseStatusException linkInvalido() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "El link para restablecer la contraseña no es válido o ya venció. Pedí uno nuevo.");
    }

    private String generarToken() {
        byte[] bytes = new byte[BYTES_TOKEN];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
