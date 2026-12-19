package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.dto.ControlDTO;
import com.sportpass.sportpass_backend.dto.ControlDTO.Resultado;
import com.sportpass.sportpass_backend.model.*;
import com.sportpass.sportpass_backend.repository.EntradaRepository;
import com.sportpass.sportpass_backend.repository.EventoRepository;
import com.sportpass.sportpass_backend.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ControlServiceTest {

    private EntradaRepository entradaRepository;
    private EventoRepository eventoRepository;
    private ControlService service;

    private Usuario staff;
    private Evento evento;
    private Entrada entrada;

    @BeforeEach
    void setUp() {
        entradaRepository = mock(EntradaRepository.class);
        eventoRepository = mock(EventoRepository.class);
        UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
        service = new ControlService(entradaRepository, eventoRepository, usuarioRepository);

        staff = usuario(1L, "puerta@test.com", "Juan", Usuario.Rol.STAFF);
        when(usuarioRepository.findByEmail("puerta@test.com")).thenReturn(Optional.of(staff));

        evento = evento(10L, "Titanes vs Cóndores");
        when(eventoRepository.findById(10L)).thenReturn(Optional.of(evento));

        entrada = entrada(evento, Compra.Estado.APROBADA);
        when(entradaRepository.findByCodigoQr("abc-123")).thenReturn(Optional.of(entrada));
    }

    @Test
    void entradaValidaMarcaElIngreso() {
        when(entradaRepository.marcarIngreso(eq(5L), any(), eq(staff))).thenReturn(1);

        ControlDTO.Validacion v = validar(" abc-123 ");

        assertEquals(Resultado.VALIDA, v.resultado());
        assertEquals("Platea", v.zona());
        assertEquals("Entrada general", v.lugar());
        assertEquals("Ana", v.titular());
        assertNotNull(v.ingresadaEn());
        verify(entradaRepository).marcarIngreso(eq(5L), any(), eq(staff));
    }

    @Test
    void entradaYaUsadaNoVuelveAEntrar() {
        entrada.setIngresadaEn(LocalDateTime.of(2026, 12, 10, 20, 41));
        entrada.setIngresadaPor(staff);

        ControlDTO.Validacion v = validar("abc-123");

        assertEquals(Resultado.YA_INGRESADA, v.resultado());
        assertTrue(v.detalle().contains("20:41"), v.detalle());
        assertTrue(v.detalle().contains("Juan"), v.detalle());
        verify(entradaRepository, never()).marcarIngreso(anyLong(), any(), any());
    }

    @Test
    void dosPuertasALaVezSoloEntraUna() {
        // El UPDATE condicional no marca nada porque otra puerta ganó la carrera.
        when(entradaRepository.marcarIngreso(eq(5L), any(), eq(staff))).thenReturn(0);
        Entrada yaUsada = entrada(evento, Compra.Estado.APROBADA);
        yaUsada.setIngresadaEn(LocalDateTime.now());
        when(entradaRepository.findById(5L)).thenReturn(Optional.of(yaUsada));

        assertEquals(Resultado.YA_INGRESADA, validar("abc-123").resultado());
    }

    @Test
    void entradaDeOtroEvento() {
        entrada.getEventoZona().setEvento(evento(99L, "Lobos vs Dragones"));

        ControlDTO.Validacion v = validar("abc-123");

        assertEquals(Resultado.OTRO_EVENTO, v.resultado());
        assertTrue(v.detalle().contains("Lobos vs Dragones"));
        verify(entradaRepository, never()).marcarIngreso(anyLong(), any(), any());
    }

    @Test
    void compraNoPagada() {
        entrada.getCompra().setEstado(Compra.Estado.PENDIENTE);
        assertEquals(Resultado.NO_PAGADA, validar("abc-123").resultado());
        verify(entradaRepository, never()).marcarIngreso(anyLong(), any(), any());
    }

    @Test
    void eventoCancelado() {
        evento.setEstado(Evento.Estado.CANCELADO);
        assertEquals(Resultado.EVENTO_CANCELADO, validar("abc-123").resultado());
        verify(entradaRepository, never()).marcarIngreso(anyLong(), any(), any());
    }

    @Test
    void codigoInexistente() {
        when(entradaRepository.findByCodigoQr("trucho")).thenReturn(Optional.empty());
        assertEquals(Resultado.INEXISTENTE, validar("trucho").resultado());
    }

    @Test
    void codigoVacioEsError() {
        assertThrows(ResponseStatusException.class, () -> validar("   "));
    }

    // ------------------------------------------------------------------ helpers

    private ControlDTO.Validacion validar(String codigo) {
        return service.validar(new ControlDTO.ValidarRequest(codigo, 10L), "puerta@test.com");
    }

    private static Usuario usuario(Long id, String email, String nombre, Usuario.Rol rol) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setEmail(email);
        u.setNombre(nombre);
        u.setRol(rol);
        return u;
    }

    private static Evento evento(Long id, String nombre) {
        Evento e = new Evento();
        e.setId(id);
        e.setNombre(nombre);
        e.setFecha(LocalDateTime.of(2026, 12, 10, 21, 0));
        e.setEstado(Evento.Estado.ACTIVO);
        return e;
    }

    private static Entrada entrada(Evento evento, Compra.Estado estado) {
        Compra compra = new Compra();
        compra.setEstado(estado);
        compra.setUsuario(usuario(2L, "ana@test.com", "Ana", Usuario.Rol.USER));

        Zona zona = new Zona();
        zona.setNombre("Platea");
        EventoZona eventoZona = new EventoZona();
        eventoZona.setEvento(evento);
        eventoZona.setZona(zona);

        Asiento asiento = new Asiento();
        asiento.setFila("GENERAL");
        asiento.setNumero(1);

        Entrada e = new Entrada();
        e.setId(5L);
        e.setCodigoQr("abc-123");
        e.setCompra(compra);
        e.setEventoZona(eventoZona);
        e.setAsiento(asiento);
        return e;
    }
}
