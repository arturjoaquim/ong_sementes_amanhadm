-- ============================================================================
-- V6: Adiciona as séries individuais do Ensino Médio em lookup.niveis_ensino
-- ============================================================================

INSERT INTO lookup.niveis_ensino (nome, descricao, criado_por_id)
SELECT '1º Ano - Ensino Médio', 'Ensino Médio - 1ª série', 1
WHERE NOT EXISTS (
    SELECT 1 FROM lookup.niveis_ensino WHERE nome = '1º Ano - Ensino Médio'
);

INSERT INTO lookup.niveis_ensino (nome, descricao, criado_por_id)
SELECT '2º Ano - Ensino Médio', 'Ensino Médio - 2ª série', 1
WHERE NOT EXISTS (
    SELECT 1 FROM lookup.niveis_ensino WHERE nome = '2º Ano - Ensino Médio'
);

INSERT INTO lookup.niveis_ensino (nome, descricao, criado_por_id)
SELECT '3º Ano - Ensino Médio', 'Ensino Médio - 3ª série', 1
WHERE NOT EXISTS (
    SELECT 1 FROM lookup.niveis_ensino WHERE nome = '3º Ano - Ensino Médio'
);
