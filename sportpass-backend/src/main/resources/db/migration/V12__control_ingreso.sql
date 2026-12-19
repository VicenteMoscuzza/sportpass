-- Control de ingreso al estadio: cada entrada registra cuándo y quién la validó en la puerta.
ALTER TABLE entradas ADD COLUMN ingresada_en TIMESTAMP;
ALTER TABLE entradas ADD COLUMN ingresada_por BIGINT REFERENCES usuarios(id);

-- El escáner busca por código; además, dos entradas nunca pueden tener el mismo código.
CREATE UNIQUE INDEX ux_entradas_codigo_qr ON entradas (codigo_qr);

-- Rol nuevo STAFF (personal de las puertas): la columna rol es texto, solo se documenta el valor.
COMMENT ON COLUMN usuarios.rol IS 'USER, STAFF (control de ingreso) o ADMIN';
