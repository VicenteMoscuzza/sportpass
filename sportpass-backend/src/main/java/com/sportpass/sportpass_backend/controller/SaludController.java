package com.sportpass.sportpass_backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * GET /api/salud: responde enseguida y no consulta la base.
 * Lo usa el health check del hosting y el ping que mantiene despierto el plan gratis.
 */
@RestController
public class SaludController {

    @GetMapping("/api/salud")
    public Map<String, String> salud() {
        return Map.of("estado", "ok");
    }
}
