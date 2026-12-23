-- ============================================================================
-- V10: Adiciona e-mail em sistema.usuarios e tabela de tokens de recuperacao
-- ============================================================================

ALTER TABLE sistema.usuarios
    ADD COLUMN IF NOT EXISTS email VARCHAR(150);

CREATE TABLE IF NOT EXISTS sistema.tokens_recuperacao_senha (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  BIGINT      NOT NULL REFERENCES sistema.usuarios(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL UNIQUE,
    expira_em   TIMESTAMP   NOT NULL,
    usado_em    TIMESTAMP,
    criado_em   TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tokens_recuperacao_usuario
    ON sistema.tokens_recuperacao_senha (usuario_id);

CREATE INDEX IF NOT EXISTS idx_tokens_recuperacao_expira_em
    ON sistema.tokens_recuperacao_senha (expira_em);

GRANT SELECT, INSERT, UPDATE, DELETE ON sistema.tokens_recuperacao_senha TO ong_app;
GRANT SELECT ON sistema.tokens_recuperacao_senha TO ong_readonly;
GRANT USAGE, SELECT ON SEQUENCE sistema.tokens_recuperacao_senha_id_seq TO ong_app;
