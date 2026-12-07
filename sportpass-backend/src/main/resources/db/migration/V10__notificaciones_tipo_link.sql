-- Notificaciones del header: tipo (para el ícono) y a dónde lleva al tocarla.
ALTER TABLE notificaciones ADD COLUMN tipo VARCHAR(30);
ALTER TABLE notificaciones ADD COLUMN link VARCHAR(255);

-- Se listan siempre las últimas de un usuario.
CREATE INDEX idx_notificaciones_usuario_fecha ON notificaciones (usuario_id, fecha DESC);
