-- Red de seguridad contra la sobreventa: la base rechaza capacidad negativa
-- aunque algún bug en el código intentara vender de más.
ALTER TABLE evento_zonas
    ADD CONSTRAINT chk_evento_zonas_capacidad_no_negativa
    CHECK (capacidad_disponible IS NULL OR capacidad_disponible >= 0);

-- Para buscar rápido las reservas pendientes vencidas.
CREATE INDEX idx_compras_estado_fecha ON compras (estado, fecha);
