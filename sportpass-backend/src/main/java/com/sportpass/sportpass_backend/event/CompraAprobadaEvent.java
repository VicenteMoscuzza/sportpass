package com.sportpass.sportpass_backend.event;

/** Se publica cuando una compra pasa a APROBADA (una sola vez por compra). */
public record CompraAprobadaEvent(Long compraId) {}
