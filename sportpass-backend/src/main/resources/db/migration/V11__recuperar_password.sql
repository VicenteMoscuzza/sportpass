-- Links para restablecer la contraseña ("olvidé mi contraseña").
-- Se guarda el hash SHA-256 del token, nunca el token: con una copia de la base no se pueden usar los links.
CREATE TABLE password_reset_tokens (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    creado_en TIMESTAMP NOT NULL DEFAULT NOW(),
    expira_en TIMESTAMP NOT NULL,
    usado_en TIMESTAMP
);

CREATE INDEX idx_password_reset_usuario ON password_reset_tokens (usuario_id, creado_en DESC);
