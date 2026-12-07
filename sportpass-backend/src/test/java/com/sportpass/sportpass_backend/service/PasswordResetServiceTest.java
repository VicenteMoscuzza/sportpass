package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.model.PasswordResetToken;
import com.sportpass.sportpass_backend.model.Usuario;
import com.sportpass.sportpass_backend.repository.PasswordResetTokenRepository;
import com.sportpass.sportpass_backend.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PasswordResetServiceTest {

    private PasswordResetTokenRepository tokenRepository;
    private UsuarioRepository usuarioRepository;
    private PasswordEncoder passwordEncoder;
    private EmailService emailService;
    private PasswordResetService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        tokenRepository = mock(PasswordResetTokenRepository.class);
        usuarioRepository = mock(UsuarioRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        emailService = mock(EmailService.class);
        EnlacesEvento enlaces = new EnlacesEvento("America/Argentina/Buenos_Aires", "http://localhost:4200");
        service = new PasswordResetService(tokenRepository, usuarioRepository, passwordEncoder, emailService, enlaces);

        usuario = new Usuario();
        usuario.setId(7L);
        usuario.setEmail("ana@test.com");
        usuario.setNombre("Ana");
        usuario.setPassword("hash-viejo");
    }

    @Test
    void emailSinCuentaNoGuardaNiMandaNada() {
        when(usuarioRepository.findByEmail("nadie@test.com")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> service.solicitar("nadie@test.com"));

        verify(tokenRepository, never()).save(any());
        verifyNoInteractions(emailService);
    }

    @Test
    void guardaSoloElHashYMandaElTokenPorMail() {
        when(usuarioRepository.findByEmail("ana@test.com")).thenReturn(Optional.of(usuario));

        service.solicitar(" ana@test.com ");

        ArgumentCaptor<PasswordResetToken> guardado = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(guardado.capture());
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviarRecuperacion(eq("ana@test.com"), eq("Ana"), link.capture(), eq(30));
        verify(tokenRepository).anularPendientes(eq(7L), any());

        String token = link.getValue().substring(link.getValue().indexOf("token=") + 6);
        assertTrue(link.getValue().startsWith("http://localhost:4200/auth/restablecer?token="));
        assertNotEquals(token, guardado.getValue().getTokenHash(), "No se debe guardar el token en claro");
        assertEquals(PasswordResetService.hash(token), guardado.getValue().getTokenHash());
        assertTrue(guardado.getValue().getExpiraEn().isAfter(LocalDateTime.now().plusMinutes(29)));
    }

    @Test
    void ignoraPedidosRepetidosDentroDelMinuto() {
        when(usuarioRepository.findByEmail("ana@test.com")).thenReturn(Optional.of(usuario));
        when(tokenRepository.existsByUsuarioIdAndCreadoEnAfter(eq(7L), any())).thenReturn(true);

        service.solicitar("ana@test.com");

        verify(tokenRepository, never()).save(any());
        verifyNoInteractions(emailService);
    }

    @Test
    void restableceConLinkValido() {
        PasswordResetToken registro = registro(LocalDateTime.now().plusMinutes(10), null);
        when(tokenRepository.findByTokenHash(PasswordResetService.hash("abc"))).thenReturn(Optional.of(registro));
        when(passwordEncoder.encode("nueva123")).thenReturn("hash-nuevo");

        service.restablecer("abc", "nueva123");

        assertEquals("hash-nuevo", usuario.getPassword());
        verify(tokenRepository).anularPendientes(eq(7L), any());
        verify(emailService).enviarAvisoPasswordCambiada("ana@test.com", "Ana");
    }

    @Test
    void rechazaLinkVencido() {
        PasswordResetToken registro = registro(LocalDateTime.now().minusMinutes(1), null);
        when(tokenRepository.findByTokenHash(PasswordResetService.hash("abc"))).thenReturn(Optional.of(registro));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.restablecer("abc", "nueva123"));
        assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
        assertEquals("hash-viejo", usuario.getPassword());
    }

    @Test
    void rechazaLinkYaUsado() {
        PasswordResetToken registro = registro(LocalDateTime.now().plusMinutes(10), LocalDateTime.now().minusMinutes(2));
        when(tokenRepository.findByTokenHash(PasswordResetService.hash("abc"))).thenReturn(Optional.of(registro));

        assertThrows(ResponseStatusException.class, () -> service.restablecer("abc", "nueva123"));
        assertEquals("hash-viejo", usuario.getPassword());
    }

    @Test
    void rechazaPasswordCorta() {
        PasswordResetToken registro = registro(LocalDateTime.now().plusMinutes(10), null);
        when(tokenRepository.findByTokenHash(PasswordResetService.hash("abc"))).thenReturn(Optional.of(registro));

        assertThrows(ResponseStatusException.class, () -> service.restablecer("abc", "123"));
        assertEquals("hash-viejo", usuario.getPassword());
        verify(tokenRepository, never()).anularPendientes(anyLong(), any());
    }

    private PasswordResetToken registro(LocalDateTime expira, LocalDateTime usado) {
        PasswordResetToken t = new PasswordResetToken();
        t.setUsuario(usuario);
        t.setTokenHash("x");
        t.setCreadoEn(LocalDateTime.now().minusMinutes(5));
        t.setExpiraEn(expira);
        t.setUsadoEn(usado);
        return t;
    }
}
