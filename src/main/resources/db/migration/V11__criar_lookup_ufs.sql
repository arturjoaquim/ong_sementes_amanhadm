-- ============================================================================
-- V11: Cria tabela lookup.ufs (27 UFs do Brasil) e migra pessoas.enderecos
--      de uf_sigla CHAR(2) para uf_id BIGINT REFERENCES lookup.ufs(id)
-- ============================================================================

CREATE TABLE IF NOT EXISTS lookup.ufs (
    id BIGSERIAL PRIMARY KEY,
    nome VARCHAR(50) NOT NULL,
    sigla CHAR(2) NOT NULL UNIQUE
);

INSERT INTO lookup.ufs (nome, sigla) VALUES
    ('Acre', 'AC'),
    ('Alagoas', 'AL'),
    ('Amapá', 'AP'),
    ('Amazonas', 'AM'),
    ('Bahia', 'BA'),
    ('Ceará', 'CE'),
    ('Distrito Federal', 'DF'),
    ('Espírito Santo', 'ES'),
    ('Goiás', 'GO'),
    ('Maranhão', 'MA'),
    ('Mato Grosso', 'MT'),
    ('Mato Grosso do Sul', 'MS'),
    ('Minas Gerais', 'MG'),
    ('Pará', 'PA'),
    ('Paraíba', 'PB'),
    ('Paraná', 'PR'),
    ('Pernambuco', 'PE'),
    ('Piauí', 'PI'),
    ('Rio de Janeiro', 'RJ'),
    ('Rio Grande do Norte', 'RN'),
    ('Rio Grande do Sul', 'RS'),
    ('Rondônia', 'RO'),
    ('Roraima', 'RR'),
    ('Santa Catarina', 'SC'),
    ('São Paulo', 'SP'),
    ('Sergipe', 'SE'),
    ('Tocantins', 'TO')
ON CONFLICT (sigla) DO NOTHING;

ALTER TABLE pessoas.enderecos
    ADD COLUMN IF NOT EXISTS uf_id BIGINT REFERENCES lookup.ufs(id);

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = 'pessoas'
          AND table_name = 'enderecos'
          AND column_name = 'uf_sigla'
    ) THEN
        UPDATE pessoas.enderecos e
        SET uf_id = u.id
        FROM lookup.ufs u
        WHERE e.uf_id IS NULL
          AND e.uf_sigla IS NOT NULL
          AND UPPER(TRIM(e.uf_sigla)) = u.sigla;

        ALTER TABLE pessoas.enderecos DROP COLUMN uf_sigla;
    END IF;
END
$$;
