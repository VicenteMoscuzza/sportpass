package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.model.Estadio;
import com.sportpass.sportpass_backend.model.Evento;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class EnlacesEventoTest {

    private final EnlacesEvento enlaces = new EnlacesEvento("America/Argentina/Buenos_Aires", "http://localhost:4200/");

    private Evento evento() {
        Estadio estadio = new Estadio();
        estadio.setNombre("Estadio Olímpico del Norte");
        estadio.setDireccion("Av. Libertadores 1500");
        estadio.setCiudad("Buenos Aires");
        Evento evento = new Evento();
        evento.setNombre("Titanes FC vs Cóndores AC");
        evento.setDescripcion("Fecha 8 - Liga Nacional; clásico");
        evento.setFecha(LocalDateTime.of(2026, 12, 10, 21, 0));
        evento.setEstadio(estadio);
        return evento;
    }

    @Test
    void googleCalendarUsaHoraUtcYDuracionDeDosHoras() {
        String url = enlaces.googleCalendarUrl(evento());
        // 21:00 en Argentina (UTC-3) = 00:00 UTC del día siguiente
        assertTrue(url.contains("dates=20261211T000000Z/20261211T020000Z"), url);
        assertTrue(url.startsWith("https://calendar.google.com/calendar/render?action=TEMPLATE"), url);
        assertFalse(url.contains(" "), url);
    }

    @Test
    void comoLlegarApuntaAGoogleMaps() {
        String url = enlaces.comoLlegarUrl(evento().getEstadio());
        assertTrue(url.startsWith("https://www.google.com/maps/search/?api=1&query="), url);
        assertFalse(url.contains(" "), url);
    }

    @Test
    void icsEsValidoYEscapaCaracteres() {
        String ics = enlaces.ics(evento(), "compra-1@sportpass");
        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"));
        assertTrue(ics.contains("DTSTART:20261211T000000Z\r\n"));
        assertTrue(ics.contains("DTEND:20261211T020000Z\r\n"));
        assertTrue(ics.contains("UID:compra-1@sportpass\r\n"));
        assertTrue(ics.contains("Liga Nacional\\; clásico"), ics);
        assertTrue(ics.contains("URL:http://localhost:4200/mis-entradas"), ics);
        for (String linea : ics.split("\r\n")) {
            assertTrue(linea.length() <= 75, "Línea demasiado larga: " + linea);
        }
    }
}
