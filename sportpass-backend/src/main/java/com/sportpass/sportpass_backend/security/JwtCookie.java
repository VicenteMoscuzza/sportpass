package com.sportpass.sportpass_backend.security;

import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;

/**
 * Arma el cookie de sesión ("jwt") siempre con los mismos atributos, al crearlo y al borrarlo
 * (si difieren, el navegador no borra el cookie en el logout).
 *
 * - HttpOnly: el JavaScript de la página no puede leerlo.
 * - Secure: solo viaja por HTTPS. Por defecto se activa solo si app.frontend-url es https,
 *   así en desarrollo (http://localhost) sigue andando. Se puede forzar con SPORTPASS_COOKIE_SECURE.
 * - SameSite=Lax: el navegador no lo manda en POST/PUT/DELETE que vengan de otro sitio.
 *   Es la protección contra CSRF (el CSRF de Spring está desactivado porque la API es stateless).
 *   "None" solo hace falta si frontend y backend quedan en dominios distintos sin proxy, y obliga a Secure.
 */
@Slf4j
@Component
public class JwtCookie {

    public static final String NOMBRE = "jwt";
    private static final Set<String> SAME_SITE_VALIDOS = Set.of("Strict", "Lax", "None");

    private final boolean secure;
    private final String sameSite;
    private final Duration duracion;

    public JwtCookie(@Value("${app.cookie.secure:}") String secure,
                     @Value("${app.cookie.same-site:Lax}") String sameSite,
                     @Value("${app.frontend-url}") String frontendUrl,
                     @Value("${jwt.expiration}") long expiracionMs) {
        this.sameSite = normalizarSameSite(sameSite);
        boolean secureConfigurado = secure.isBlank()
                ? frontendUrl.toLowerCase().startsWith("https://")
                : Boolean.parseBoolean(secure.trim());
        if ("None".equals(this.sameSite) && !secureConfigurado) {
            log.warn("SameSite=None requiere Secure: se activa Secure en el cookie de sesión");
            secureConfigurado = true;
        }
        this.secure = secureConfigurado;
        this.duracion = Duration.ofMillis(expiracionMs);
        log.info("Cookie de sesión: Secure={}, SameSite={}", this.secure, this.sameSite);
    }

    public void escribir(HttpServletResponse response, String token) {
        response.addHeader(HttpHeaders.SET_COOKIE, base(token).maxAge(duracion).build().toString());
    }

    public void borrar(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, base("").maxAge(0).build().toString());
    }

    private ResponseCookie.ResponseCookieBuilder base(String valor) {
        return ResponseCookie.from(NOMBRE, valor)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path("/");
    }

    private static String normalizarSameSite(String valor) {
        String v = valor == null || valor.isBlank() ? "Lax"
                : valor.trim().substring(0, 1).toUpperCase() + valor.trim().substring(1).toLowerCase();
        if (!SAME_SITE_VALIDOS.contains(v)) {
            throw new IllegalStateException("app.cookie.same-site inválido: " + valor + " (usar Strict, Lax o None)");
        }
        return v;
    }
}
