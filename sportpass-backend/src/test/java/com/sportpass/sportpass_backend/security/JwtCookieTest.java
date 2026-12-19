package com.sportpass.sportpass_backend.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

class JwtCookieTest {

    private static final long UN_DIA_MS = 86_400_000L;

    @Test
    void enDesarrolloConHttpNoEsSecure() {
        String cookie = escribir(new JwtCookie("", "Lax", "http://localhost:4200", UN_DIA_MS));

        assertTrue(cookie.startsWith("jwt=token;"), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
        assertTrue(cookie.contains("SameSite=Lax"), cookie);
        assertTrue(cookie.contains("Max-Age=86400"), cookie);
        assertFalse(cookie.contains("Secure"), cookie);
    }

    @Test
    void conFrontendHttpsEsSecureAutomaticamente() {
        String cookie = escribir(new JwtCookie("", "Lax", "https://sportpass.com", UN_DIA_MS));
        assertTrue(cookie.contains("Secure"), cookie);
    }

    @Test
    void secureSePuedeForzar() {
        String cookie = escribir(new JwtCookie("true", "Lax", "http://localhost:4200", UN_DIA_MS));
        assertTrue(cookie.contains("Secure"), cookie);
    }

    @Test
    void sameSiteNoneObligaASecure() {
        String cookie = escribir(new JwtCookie("false", "none", "http://localhost:4200", UN_DIA_MS));
        assertTrue(cookie.contains("SameSite=None"), cookie);
        assertTrue(cookie.contains("Secure"), cookie);
    }

    @Test
    void borrarUsaLosMismosAtributos() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new JwtCookie("", "Lax", "https://sportpass.com", UN_DIA_MS).borrar(response);
        String cookie = response.getHeader(HttpHeaders.SET_COOKIE);

        assertTrue(cookie.contains("Max-Age=0"), cookie);
        assertTrue(cookie.contains("Secure"), cookie);
        assertTrue(cookie.contains("SameSite=Lax"), cookie);
        assertTrue(cookie.contains("Path=/"), cookie);
    }

    @Test
    void sameSiteInvalidoFallaAlArrancar() {
        assertThrows(IllegalStateException.class,
                () -> new JwtCookie("", "cualquiera", "http://localhost:4200", UN_DIA_MS));
    }

    private static String escribir(JwtCookie jwtCookie) {
        MockHttpServletResponse response = new MockHttpServletResponse();
        jwtCookie.escribir(response, "token");
        return response.getHeader(HttpHeaders.SET_COOKIE);
    }
}
