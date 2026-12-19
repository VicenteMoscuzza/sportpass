package com.sportpass.sportpass_backend.service;

import com.sportpass.sportpass_backend.model.Compra;
import com.sportpass.sportpass_backend.model.Entrada;
import com.sportpass.sportpass_backend.model.Evento;
import com.sportpass.sportpass_backend.repository.CompraRepository;
import com.sportpass.sportpass_backend.repository.EntradaRepository;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import static org.springframework.web.util.HtmlUtils.htmlEscape;

@Slf4j
@Service
public class EmailService {

    private static final Locale ES_AR = Locale.forLanguageTag("es-AR");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", ES_AR);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm", ES_AR);

    private final JavaMailSender mailSender;
    private final CompraRepository compraRepository;
    private final EntradaRepository entradaRepository;
    private final QrService qrService;
    private final EnlacesEvento enlaces;
    private final TransactionTemplate lectura;
    /** Dirección que aparece como remitente. Con Gmail es la misma cuenta; con otro proveedor, un remitente verificado. */
    private final String remitente;
    private final String remitenteNombre;

    public EmailService(JavaMailSender mailSender, CompraRepository compraRepository,
                        EntradaRepository entradaRepository, QrService qrService,
                        EnlacesEvento enlaces, PlatformTransactionManager txManager,
                        @Value("${app.mail.from}") String remitente,
                        @Value("${app.mail.from-name:SportPass}") String remitenteNombre) {
        this.remitente = remitente;
        this.remitenteNombre = remitenteNombre;
        this.mailSender = mailSender;
        this.compraRepository = compraRepository;
        this.entradaRepository = entradaRepository;
        this.qrService = qrService;
        this.enlaces = enlaces;
        this.lectura = new TransactionTemplate(txManager);
        this.lectura.setReadOnly(true);
    }

    // ------------------------------------------------------------------ bienvenida

    @Async
    public void enviarBienvenida(String email, String nombre) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(remitente, remitenteNombre);

            helper.setTo(email);
            helper.setSubject("¡Bienvenido a SportPass! 🎟️");
            helper.setText(buildEmailBienvenida(nombre), true);

            mailSender.send(message);
        } catch (Exception e) {
            log.warn("Error enviando el mail de bienvenida a {}: {}", email, e.getMessage());
        }
    }

    // ------------------------------------------------------------------ entradas

    /** Datos del mail, leídos dentro de una transacción y ya listos para usar fuera de ella. */
    private record EntradaMail(Long id, String zona, String lugar, String codigo) {}

    private record CompraMail(Long id, String email, String nombre, BigDecimal total, Evento evento,
                              String estadioNombre, String estadioDireccion, String estadioCiudad,
                              String googleCalendarUrl, String comoLlegarUrl, String ics,
                              List<EntradaMail> entradas) {}

    /**
     * Mail de confirmación con las entradas: un QR por entrada (como imagen embebida),
     * links para agregar al calendario y cómo llegar, y el archivo .ics adjunto.
     */
    public void enviarEntradas(Long compraId) {
        CompraMail datos;
        try {
            datos = lectura.execute(status -> cargarCompra(compraId));
        } catch (Exception e) {
            log.error("No se pudieron leer los datos de la compra {} para el mail", compraId, e);
            return;
        }
        if (datos == null) return;

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(remitente, remitenteNombre);
            helper.setTo(datos.email());
            helper.setSubject("Tus entradas para " + datos.evento().getNombre() + " 🎟️");
            helper.setText(buildEmailEntradas(datos), true);

            // Las imágenes se agregan después del texto (requisito de MimeMessageHelper).
            for (EntradaMail e : datos.entradas()) {
                helper.addInline("qr-" + e.id(), new ByteArrayResource(qrService.png(e.codigo(), 360)), "image/png");
            }
            helper.addAttachment("evento.ics",
                    new ByteArrayResource(datos.ics().getBytes(StandardCharsets.UTF_8)), "text/calendar");

            mailSender.send(message);
            log.info("Mail de entradas de la compra {} enviado a {}", compraId, datos.email());
        } catch (Exception e) {
            log.error("Error enviando el mail de entradas de la compra {}", compraId, e);
        }
    }

    private CompraMail cargarCompra(Long compraId) {
        Compra compra = compraRepository.findById(compraId).orElse(null);
        if (compra == null || compra.getEstado() != Compra.Estado.APROBADA) return null;

        List<Entrada> entradas = entradaRepository.findByCompraId(compraId);
        if (entradas.isEmpty()) return null;

        Evento evento = entradas.get(0).getEventoZona().getEvento();
        List<EntradaMail> entradasMail = entradas.stream().map(e -> new EntradaMail(
                e.getId(),
                e.getEventoZona().getZona().getNombre(),
                "GENERAL".equals(e.getAsiento().getFila())
                        ? "Entrada general"
                        : "Palco " + e.getAsiento().getFila() + " · Asiento " + e.getAsiento().getNumero(),
                e.getCodigoQr())).toList();

        return new CompraMail(
                compra.getId(),
                compra.getUsuario().getEmail(),
                compra.getUsuario().getNombre(),
                compra.getTotal(),
                evento,
                evento.getEstadio().getNombre(),
                evento.getEstadio().getDireccion(),
                evento.getEstadio().getCiudad(),
                enlaces.googleCalendarUrl(evento),
                enlaces.comoLlegarUrl(evento.getEstadio()),
                enlaces.ics(evento, "compra-" + compra.getId() + "@sportpass"),
                entradasMail);
    }

    private String buildEmailEntradas(CompraMail d) {
        Evento ev = d.evento();
        String fecha = FECHA.format(ev.getFecha());
        fecha = Character.toUpperCase(fecha.charAt(0)) + fecha.substring(1);

        StringBuilder entradasHtml = new StringBuilder();
        for (EntradaMail e : d.entradas()) {
            entradasHtml.append("""
                <tr><td style="padding:0 0 12px;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"
                         style="border:1px dashed #333333;border-radius:12px;">
                    <tr>
                      <td width="132" style="padding:16px;">
                        <img src="cid:qr-%d" width="120" height="120" alt="QR de la entrada"
                             style="display:block;border-radius:6px;background:#ffffff;">
                      </td>
                      <td style="padding:16px 16px 16px 0;vertical-align:middle;">
                        <div style="font-size:16px;color:#f0f0f0;">%s</div>
                        <div style="font-size:14px;color:#888888;margin-top:2px;">%s</div>
                        <div style="font-family:monospace;font-size:11px;color:#666666;margin-top:10px;word-break:break-all;">%s</div>
                      </td>
                    </tr>
                  </table>
                </td></tr>
                """.formatted(e.id(), htmlEscape(e.zona()), htmlEscape(e.lugar()), htmlEscape(e.codigo())));
        }

        String total = NumberFormat.getCurrencyInstance(ES_AR).format(d.total());
        String boton = "display:inline-block;padding:11px 18px;border-radius:8px;text-decoration:none;font-size:14px;margin:0 8px 8px 0;";

        return """
            <!DOCTYPE html>
            <html lang="es">
            <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width"></head>
            <body style="margin:0;padding:0;background:#0a0a0a;font-family:'Helvetica Neue',Arial,sans-serif;color:#f0f0f0;">
              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#0a0a0a;">
                <tr><td align="center" style="padding:32px 12px;">
                  <table role="presentation" width="560" cellpadding="0" cellspacing="0"
                         style="max-width:560px;width:100%%;background:#111111;border:1px solid #222222;border-radius:16px;">
                    <tr><td style="padding:28px 32px;border-bottom:1px solid #222222;">
                      <span style="font-family:monospace;font-size:13px;letter-spacing:0.1em;text-transform:uppercase;color:#e8ff47;">⬡ SportPass</span>
                    </td></tr>

                    <tr><td style="padding:32px 32px 8px;">
                      <div style="font-family:monospace;font-size:11px;letter-spacing:0.1em;text-transform:uppercase;color:#e8ff47;">Pago aprobado · Compra #%d</div>
                      <h1 style="font-size:26px;font-weight:300;margin:12px 0 8px;color:#f0f0f0;">¡Listo, %s! Ya tenés tus entradas</h1>
                      <p style="font-size:15px;color:#888888;line-height:1.6;margin:0;">Mostrá el QR de cada entrada en el ingreso al estadio.</p>
                    </td></tr>

                    <tr><td style="padding:24px 32px;">
                      <div style="font-size:20px;color:#f0f0f0;">%s</div>
                      <div style="font-size:14px;color:#888888;margin-top:6px;">%s · %s hs</div>
                      <div style="font-size:14px;color:#888888;margin-top:2px;">%s · %s, %s</div>
                    </td></tr>

                    <tr><td style="padding:0 32px 8px;">
                      <a href="%s" style="%sbackground:#e8ff47;color:#0a0a0a;font-weight:600;">📅 Agregar a Google Calendar</a>
                      <a href="%s" style="%sborder:1px solid #333333;color:#f0f0f0;">📍 Cómo llegar</a>
                      <div style="font-size:12px;color:#666666;margin-top:4px;">¿Usás otro calendario? Abrí el archivo <b>evento.ics</b> adjunto.</div>
                    </td></tr>

                    <tr><td style="padding:24px 32px 12px;">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                        %s
                      </table>
                    </td></tr>

                    <tr><td style="padding:0 32px 28px;">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="border-top:1px solid #222222;">
                        <tr>
                          <td style="padding-top:16px;font-size:14px;color:#888888;">Total pagado</td>
                          <td align="right" style="padding-top:16px;font-family:monospace;font-size:16px;color:#f0f0f0;">%s</td>
                        </tr>
                      </table>
                      <a href="%s" style="display:inline-block;margin-top:20px;font-size:14px;color:#e8ff47;">Ver mis entradas en SportPass →</a>
                    </td></tr>

                    <tr><td style="padding:20px 32px;border-top:1px solid #222222;font-size:12px;color:#555555;">
                      SportPass · No compartas estos códigos: cada QR habilita un solo ingreso.
                    </td></tr>
                  </table>
                </td></tr>
              </table>
            </body>
            </html>
            """.formatted(
                d.id(), htmlEscape(d.nombre()),
                htmlEscape(ev.getNombre()), fecha, HORA.format(ev.getFecha()),
                htmlEscape(d.estadioNombre()), htmlEscape(d.estadioDireccion()), htmlEscape(d.estadioCiudad()),
                htmlEscape(d.googleCalendarUrl()), boton,
                htmlEscape(d.comoLlegarUrl()), boton,
                entradasHtml,
                total,
                htmlEscape(enlaces.misEntradasUrl()));
    }

    // ------------------------------------------------------------------ contraseña

    @Async
    public void enviarRecuperacion(String email, String nombre, String link, int minutosValidez) {
        String cuerpo = """
            <h1 style="font-size:24px;font-weight:300;margin:0 0 16px;color:#f0f0f0;">Restablecé tu contraseña</h1>
            <p style="font-size:15px;color:#888888;line-height:1.6;margin:0 0 16px;">
              Hola, %s. Recibimos un pedido para restablecer la contraseña de tu cuenta de SportPass.
            </p>
            <a href="%s" style="display:inline-block;background:#e8ff47;color:#0a0a0a;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:600;font-size:14px;">
              Elegir una nueva contraseña
            </a>
            <p style="font-size:13px;color:#666666;line-height:1.6;margin:24px 0 0;">
              El link vence en %d minutos y sirve una sola vez.<br>
              Si no fuiste vos, ignorá este mail: tu contraseña no cambia.
            </p>
            """.formatted(htmlEscape(nombre), htmlEscape(link), minutosValidez);
        enviarSimple(email, "Restablecé tu contraseña de SportPass", cuerpo);
    }

    @Async
    public void enviarAvisoPasswordCambiada(String email, String nombre) {
        String cuerpo = """
            <h1 style="font-size:24px;font-weight:300;margin:0 0 16px;color:#f0f0f0;">Cambiaste tu contraseña</h1>
            <p style="font-size:15px;color:#888888;line-height:1.6;margin:0 0 16px;">
              Hola, %s. La contraseña de tu cuenta de SportPass se cambió recién.
            </p>
            <p style="font-size:15px;color:#888888;line-height:1.6;margin:0;">
              Si no fuiste vos, entrá a <a href="%s/auth/recuperar" style="color:#e8ff47;">restablecer contraseña</a>
              cuanto antes para recuperar el acceso.
            </p>
            """.formatted(htmlEscape(nombre), htmlEscape(enlaces.frontendUrl()));
        enviarSimple(email, "Tu contraseña de SportPass cambió", cuerpo);
    }

    /** Mail con el diseño de SportPass y un bloque de contenido. */
    private void enviarSimple(String email, String asunto, String cuerpoHtml) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(remitente, remitenteNombre);
            helper.setTo(email);
            helper.setSubject(asunto);
            helper.setText("""
                <!DOCTYPE html>
                <html lang="es">
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width"></head>
                <body style="margin:0;padding:0;background:#0a0a0a;font-family:'Helvetica Neue',Arial,sans-serif;color:#f0f0f0;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#0a0a0a;">
                    <tr><td align="center" style="padding:32px 12px;">
                      <table role="presentation" width="560" cellpadding="0" cellspacing="0"
                             style="max-width:560px;width:100%%;background:#111111;border:1px solid #222222;border-radius:16px;">
                        <tr><td style="padding:28px 32px;border-bottom:1px solid #222222;">
                          <span style="font-family:monospace;font-size:13px;letter-spacing:0.1em;text-transform:uppercase;color:#e8ff47;">⬡ SportPass</span>
                        </td></tr>
                        <tr><td style="padding:32px;">%s</td></tr>
                        <tr><td style="padding:20px 32px;border-top:1px solid #222222;font-size:12px;color:#555555;">
                          SportPass · Este es un mail automático, no hace falta responderlo.
                        </td></tr>
                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(cuerpoHtml), true);
            mailSender.send(message);
        } catch (Exception e) {
            log.error("Error enviando el mail \"{}\" a {}", asunto, email, e);
        }
    }

    private String buildEmailBienvenida(String nombre) {
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="UTF-8">
              <style>
                body { font-family: 'Helvetica Neue', Arial, sans-serif; background: #0a0a0a; color: #f0f0f0; margin: 0; padding: 0; }
                .container { max-width: 560px; margin: 40px auto; background: #111111; border: 1px solid #222222; border-radius: 16px; overflow: hidden; }
                .header { padding: 40px; border-bottom: 1px solid #222222; }
                .logo { font-size: 13px; letter-spacing: 0.1em; text-transform: uppercase; color: #e8ff47; font-family: monospace; }
                .body { padding: 40px; }
                h1 { font-size: 28px; font-weight: 300; margin: 0 0 16px; color: #f0f0f0; }
                p { font-size: 15px; color: #888888; line-height: 1.6; margin: 0 0 16px; }
                .btn { display: inline-block; background: #e8ff47; color: #0a0a0a; padding: 12px 28px; border-radius: 8px; text-decoration: none; font-weight: 500; font-size: 14px; margin-top: 8px; }
                .footer { padding: 24px 40px; border-top: 1px solid #222222; font-size: 12px; color: #444444; }
              </style>
            </head>
            <body>
              <div class="container">
                <div class="header">
                  <span class="logo">⬡ SportPass</span>
                </div>
                <div class="body">
                  <h1>Hola, %s 👋</h1>
                  <p>Tu cuenta fue creada exitosamente. Ya podés ver y comprar entradas para los próximos eventos deportivos.</p>
                  <p>Encontrá los mejores partidos, elegí tu zona y asegurá tu lugar en el estadio.</p>
                  <a href="%s" class="btn">Ver eventos →</a>
                </div>
                <div class="footer">
                  SportPass · Si no creaste esta cuenta, podés ignorar este mensaje.
                </div>
              </div>
            </body>
            </html>
            """.formatted(htmlEscape(nombre), htmlEscape(enlaces.frontendUrl()));
    }
}
