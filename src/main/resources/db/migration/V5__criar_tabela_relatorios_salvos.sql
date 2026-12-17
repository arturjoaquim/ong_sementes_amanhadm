-- ============================================================================
-- V4: Criação da tabela de modelos de relatórios salvos ("Meus Relatórios")
-- ============================================================================

CREATE TABLE sistema.relatorios_salvos (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome              VARCHAR(120) NOT NULL,
    descricao         VARCHAR(255),
    dataset_key       VARCHAR(50)  NOT NULL,
    colunas_json      TEXT         NOT NULL,
    filtros_json      TEXT         NOT NULL DEFAULT '{}',
    ordenacao_campo   VARCHAR(60),
    ordenacao_direcao VARCHAR(4)   DEFAULT 'ASC',
    compartilhado     BOOLEAN      NOT NULL DEFAULT FALSE,
    criado_em         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    criado_por_id     BIGINT       NOT NULL REFERENCES sistema.usuarios(id),
    atualizado_em     TIMESTAMP,
    atualizado_por_id BIGINT       REFERENCES sistema.usuarios(id)
);

CREATE INDEX idx_relatorios_salvos_criado_por ON sistema.relatorios_salvos (criado_por_id);
CREATE INDEX idx_relatorios_salvos_compartilhado ON sistema.relatorios_salvos (compartilhado);

GRANT SELECT, INSERT, UPDATE, DELETE ON sistema.relatorios_salvos TO ong_app;
GRANT SELECT ON sistema.relatorios_salvos TO ong_readonly;
GRANT USAGE, SELECT ON SEQUENCE sistema.relatorios_salvos_id_seq TO ong_app;
