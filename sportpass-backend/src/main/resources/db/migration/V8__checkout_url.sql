-- Link de pago de Mercado Pago (init_point de la preferencia).
-- Permite retomar el pago desde "Mis entradas" mientras la reserva sigue PENDIENTE.
ALTER TABLE compras ADD COLUMN checkout_url VARCHAR(500);
