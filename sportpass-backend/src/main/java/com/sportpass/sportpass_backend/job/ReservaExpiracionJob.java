package com.sportpass.sportpass_backend.job;

import com.sportpass.sportpass_backend.service.CompraService;
import com.sportpass.sportpass_backend.service.PagoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Cada minuto busca reservas PENDIENTES vencidas. Antes de liberarlas le pregunta a
 * Mercado Pago si hubo un pago (por si el webhook no llegó); si no lo hubo, las expira.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReservaExpiracionJob {

    private final CompraService compraService;
    private final PagoService pagoService;

    @Value("${app.reserva-minutos}")
    private int reservaMinutos;

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void expirarReservasVencidas() {
        LocalDateTime limite = LocalDateTime.now().minusMinutes(reservaMinutos);
        for (Long compraId : compraService.idsPendientesAnterioresA(limite)) {
            try {
                pagoService.buscarYAplicarPago(compraId);
            } catch (Exception e) {
                // Si Mercado Pago no responde, no liberamos: podría haber un pago. Reintenta en un minuto.
                log.warn("No se pudo consultar Mercado Pago para la compra {}: {}", compraId, e.getMessage());
                continue;
            }
            compraService.expirar(compraId); // no hace nada si el pago ya la aprobó o rechazó
        }
    }
}
