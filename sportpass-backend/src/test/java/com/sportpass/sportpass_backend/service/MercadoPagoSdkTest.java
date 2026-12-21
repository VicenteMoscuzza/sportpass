package com.sportpass.sportpass_backend.service;

import com.mercadopago.MercadoPagoConfig;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.client.preference.PreferenceBackUrlsRequest;
import com.mercadopago.client.preference.PreferenceClient;
import com.mercadopago.client.preference.PreferenceItemRequest;
import com.mercadopago.client.preference.PreferenceRequest;
import com.mercadopago.exceptions.MPException;
import com.mercadopago.net.MPDefaultHttpClient;
import org.apache.http.client.HttpClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * El SDK de Mercado Pago tiene dependencias que no declara en su pom (commons-lang 2): si una
 * exclusión las saca del jar, compila igual y falla recién en producción con NoClassDefFoundError,
 * que además no lo atrapa ningún catch (Exception). Estos tests recorren el cliente HTTP real del SDK
 * hasta el envío, sin salir a la red: el HttpClient de Apache es un mock que falla con IOException.
 * El SDK la envuelve en MPException; cualquier otro error (una clase faltante) hace fallar el test.
 */
class MercadoPagoSdkTest {

    /** Cliente HTTP real del SDK con un HttpClient que nunca se conecta. */
    private static final MPDefaultHttpClient SIN_RED = new MPDefaultHttpClient(
            mock(HttpClient.class, invocacion -> { throw new IOException("sin red en el test"); })) {};

    @BeforeAll
    static void token() {
        MercadoPagoConfig.setAccessToken("TEST-token-falso-de-test");
    }

    @Test
    void crearPreferenciaLlegaHastaElEnvio() {
        String resultado = "https://sportpass.test/checkout/resultado";
        PreferenceRequest request = PreferenceRequest.builder()
                .items(List.of(PreferenceItemRequest.builder()
                        .title("Titanes FC vs Lobos FC - Platea Preferencial")
                        .quantity(2)
                        .unitPrice(new BigDecimal("20000"))
                        .currencyId("ARS")
                        .build()))
                .backUrls(PreferenceBackUrlsRequest.builder()
                        .success(resultado).failure(resultado).pending(resultado).build())
                .externalReference("1")
                .expires(true)
                .expirationDateTo(OffsetDateTime.now().plusMinutes(15))
                .autoReturn("approved")
                .build();

        assertThrows(MPException.class, () -> new PreferenceClient(SIN_RED).create(request));
    }

    @Test
    void consultarPagoLlegaHastaElEnvio() {
        // Lo usan el webhook, la pantalla de resultado y el job que expira reservas.
        assertThrows(MPException.class, () -> new PaymentClient(SIN_RED).get(123L));
    }
}
