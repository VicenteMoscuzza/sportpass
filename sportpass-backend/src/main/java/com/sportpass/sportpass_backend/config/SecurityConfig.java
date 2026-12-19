package com.sportpass.sportpass_backend.config;

import com.sportpass.sportpass_backend.security.JwtFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtFilter jwtFilter;

    @Value("${app.cors-origins:${app.frontend-url}}")
    private String corsOrigins;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // Control de ingreso en la puerta del estadio.
                .requestMatchers("/api/control/**").hasAnyRole("STAFF", "ADMIN")
                // Página de error interna de Spring: sin esto todo 400/404/409 llegaba como 403.
                .requestMatchers("/error").permitAll()
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/salud").permitAll()
                // Lectura pública de eventos: solo GET. Las escrituras van por /api/admin.
                .requestMatchers(HttpMethod.GET, "/api/eventos/**").permitAll()
                // Mercado Pago avisa los pagos acá; no confiamos en el contenido,
                // el backend consulta el pago a la API de Mercado Pago.
                .requestMatchers(HttpMethod.POST, "/api/pagos/webhook").permitAll()
                .anyRequest().authenticated())
            // Por defecto Spring responde 403 sin cuerpo tanto si no hay sesión como si falta permiso.
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, e) ->
                    responderError(response, HttpServletResponse.SC_UNAUTHORIZED, "Tenés que iniciar sesión"))
                .accessDeniedHandler((request, response, e) ->
                    responderError(response, HttpServletResponse.SC_FORBIDDEN, "No tenés permiso para hacer esto")))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * CORS: solo hace falta si el navegador llama al backend desde otro origen. En desarrollo no se usa
     * (el proxy de Angular manda /api al 8080, así que todo es el mismo origen).
     * Orígenes permitidos: app.cors-origins (lista separada por comas), por defecto app.frontend-url.
     * Nunca "*": con cookies (allowCredentials) cualquier sitio podría leer las respuestas del usuario logueado.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        List<String> origenes = Arrays.stream(corsOrigins.split(","))
                .map(String::trim)
                .map(o -> o.replaceAll("/+$", ""))
                .filter(o -> !o.isEmpty())
                .toList();
        if (origenes.contains("*")) {
            throw new IllegalStateException("app.cors-origins no puede ser \"*\" porque la API usa cookies de sesión");
        }

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origenes);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        // El frontend solo manda JSON; la sesión va en el cookie, no en un header.
        config.setAllowedHeaders(List.of("Content-Type"));
        config.setAllowCredentials(true);
        // El navegador guarda el resultado del preflight una hora.
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    /** Errores de la capa de seguridad (401 y 403) con el mismo formato que el resto de la API. */
    private static void responderError(HttpServletResponse response, int status, String mensaje) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":" + status + ",\"message\":\"" + mensaje + "\"}");
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}