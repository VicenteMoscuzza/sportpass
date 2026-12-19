package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.dto.AuthDTO;
import com.sportpass.sportpass_backend.model.Usuario;
import com.sportpass.sportpass_backend.repository.CompraRepository;
import com.sportpass.sportpass_backend.repository.UsuarioRepository;
import com.sportpass.sportpass_backend.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthServiceRegistroTest {

    private UsuarioRepository usuarioRepository;
    private EmailService emailService;
    private AuthService service;

    @BeforeEach
    void setUp() {
        usuarioRepository = mock(UsuarioRepository.class);
        emailService = mock(EmailService.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn("hash");
        JwtUtil jwtUtil = mock(JwtUtil.class);
        when(jwtUtil.generateToken(anyString(), anyString())).thenReturn("token");
        service = new AuthService(usuarioRepository, encoder, jwtUtil,
                mock(AuthenticationManager.class), emailService, mock(CompraRepository.class));
        when(usuarioRepository.existsByEmail(anyString())).thenReturn(false);
    }

    @Test
    void emailRepetidoEs409ConMensajeClaro() {
        when(usuarioRepository.existsByEmail("ana@test.com")).thenReturn(true);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.register(pedido("ana@test.com", "secreta", "Ana")));

        assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
        assertTrue(e.getReason().contains("Ya existe una cuenta"), e.getReason());
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void emailRepetidoConOtrasMayusculasTambienEs409() {
        when(usuarioRepository.existsByEmail("ana@test.com")).thenReturn(true);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.register(pedido("  Ana@Test.COM ", "secreta", "Ana")));

        assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
    }

    @Test
    void dosRegistrosALaVezElSegundoEs409() {
        // Los dos pasan el existsByEmail; el índice único de la base rechaza al segundo.
        when(usuarioRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.register(pedido("ana@test.com", "secreta", "Ana")));

        assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
        verify(emailService, never()).enviarBienvenida(anyString(), anyString());
    }

    @Test
    void guardaElEmailEnMinusculasYElNombreSinEspacios() {
        service.register(pedido(" Ana@Test.com ", "secreta", "  Ana  "));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(guardado.capture());
        assertEquals("ana@test.com", guardado.getValue().getEmail());
        assertEquals("Ana", guardado.getValue().getNombre());
        assertEquals(Usuario.Rol.USER, guardado.getValue().getRol());
    }

    @Test
    void datosInvalidosSon400() {
        assertEquals(HttpStatus.BAD_REQUEST, estado(pedido("no-es-un-email", "secreta", "Ana")));
        assertEquals(HttpStatus.BAD_REQUEST, estado(pedido(null, "secreta", "Ana")));
        assertEquals(HttpStatus.BAD_REQUEST, estado(pedido("ana@test.com", "123", "Ana")));
        assertEquals(HttpStatus.BAD_REQUEST, estado(pedido("ana@test.com", "secreta", "   ")));
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    private HttpStatus estado(AuthDTO.RegisterRequest r) {
        return (HttpStatus) assertThrows(ResponseStatusException.class, () -> service.register(r)).getStatusCode();
    }

    private static AuthDTO.RegisterRequest pedido(String email, String password, String nombre) {
        AuthDTO.RegisterRequest r = new AuthDTO.RegisterRequest();
        r.setEmail(email);
        r.setPassword(password);
        r.setNombre(nombre);
        return r;
    }
}
