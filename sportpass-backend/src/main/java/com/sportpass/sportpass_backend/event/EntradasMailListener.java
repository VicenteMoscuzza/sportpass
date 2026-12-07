package com.sportpass.sportpass_backend.event;

import com.sportpass.sportpass_backend.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Manda el mail con las entradas cuando una compra se aprueba.
 * AFTER_COMMIT: solo si la aprobación quedó guardada. @Async: el webhook de Mercado Pago
 * y la pantalla de resultado no esperan al servidor de correo.
 */
@Component
@RequiredArgsConstructor
public class EntradasMailListener {

    private final EmailService emailService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCompraAprobada(CompraAprobadaEvent event) {
        emailService.enviarEntradas(event.compraId());
    }
}
