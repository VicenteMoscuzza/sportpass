package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.model.Estadio;
import com.sportpass.sportpass_backend.model.Evento;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Links y archivos para "agregar al calendario" y "cómo llegar".
 * Un solo lugar para que el mail, Mis entradas y el detalle del evento usen exactamente lo mismo.
 */
@Component
public class EnlacesEvento {

    /** No guardamos la duración del evento: se asume la de un partido con margen. */
    private static final long DURACION_HORAS = 2;
    private static final DateTimeFormatter UTC_BASICO = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    /** Las fechas de los eventos se guardan sin zona: están en hora de Argentina. */
    private final ZoneId zona;
    private final String frontendUrl;

    public EnlacesEvento(@Value("${app.zona-horaria:America/Argentina/Buenos_Aires}") String zonaHoraria,
                         @Value("${app.frontend-url}") String frontendUrl) {
        this.zona = ZoneId.of(zonaHoraria);
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    public String comoLlegarUrl(Estadio estadio) {
        String destino = estadio.getNombre() + ", " + estadio.getDireccion() + ", " + estadio.getCiudad();
        return UriComponentsBuilder.fromUriString("https://www.google.com/maps/search/")
                .queryParam("api", "1")
                .queryParam("query", destino)
                .encode(StandardCharsets.UTF_8)
                .toUriString();
    }

    public String googleCalendarUrl(Evento evento) {
        return UriComponentsBuilder.fromUriString("https://calendar.google.com/calendar/render")
                .queryParam("action", "TEMPLATE")
                .queryParam("text", evento.getNombre())
                .queryParam("dates", utc(inicio(evento)) + "/" + utc(fin(evento)))
                .queryParam("details", detalle(evento))
                .queryParam("location", ubicacion(evento.getEstadio()))
                .encode(StandardCharsets.UTF_8)
                .toUriString();
    }

    /** Archivo iCalendar (.ics): lo abren Google Calendar, Outlook, Apple Calendar, etc. */
    public String ics(Evento evento, String uid) {
        String crlf = "\r\n";
        return "BEGIN:VCALENDAR" + crlf
                + "VERSION:2.0" + crlf
                + "PRODID:-//SportPass//Entradas//ES" + crlf
                + "CALSCALE:GREGORIAN" + crlf
                + "METHOD:PUBLISH" + crlf
                + "BEGIN:VEVENT" + crlf
                + "UID:" + uid + crlf
                + "DTSTAMP:" + utc(ZonedDateTime.now(zona)) + crlf
                + "DTSTART:" + utc(inicio(evento)) + crlf
                + "DTEND:" + utc(fin(evento)) + crlf
                + linea("SUMMARY", evento.getNombre()) + crlf
                + linea("LOCATION", ubicacion(evento.getEstadio())) + crlf
                + linea("DESCRIPTION", detalle(evento)) + crlf
                + "URL:" + frontendUrl + "/mis-entradas" + crlf
                + "END:VEVENT" + crlf
                + "END:VCALENDAR" + crlf;
    }

    public String misEntradasUrl() {
        return frontendUrl + "/mis-entradas";
    }

    public String frontendUrl() {
        return frontendUrl;
    }

    private ZonedDateTime inicio(Evento evento) {
        return evento.getFecha().atZone(zona);
    }

    private ZonedDateTime fin(Evento evento) {
        return inicio(evento).plusHours(DURACION_HORAS);
    }

    private static String utc(ZonedDateTime fecha) {
        return fecha.withZoneSameInstant(ZoneOffset.UTC).format(UTC_BASICO);
    }

    private static String ubicacion(Estadio estadio) {
        return estadio.getNombre() + ", " + estadio.getDireccion() + ", " + estadio.getCiudad();
    }

    private String detalle(Evento evento) {
        String descripcion = evento.getDescripcion() == null ? "" : evento.getDescripcion() + "\n";
        return descripcion + "Tus entradas (con QR) están en " + frontendUrl + "/mis-entradas";
    }

    /** Propiedad iCalendar con el texto escapado y plegado a 75 caracteres (RFC 5545). */
    private static String linea(String nombre, String valor) {
        String escapado = valor
                .replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n");
        String completa = nombre + ":" + escapado;
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < completa.length()) {
            int largo = Math.min(i == 0 ? 75 : 74, completa.length() - i);
            if (i > 0) sb.append("\r\n ");
            sb.append(completa, i, i + largo);
            i += largo;
        }
        return sb.toString();
    }
}
