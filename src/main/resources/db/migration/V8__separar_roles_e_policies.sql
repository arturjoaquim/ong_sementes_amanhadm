-- Migration V8: Separa Roles (perfis de negocio) de Policies (permissoes granulares)

CREATE TABLE IF NOT EXISTS sistema.policies (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome VARCHAR(80) NOT NULL UNIQUE,
    descricao TEXT,
    criado_em TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    criado_por_id BIGINT NOT NULL REFERENCES sistema.usuarios(id),
    atualizado_em TIMESTAMP,
    atualizado_por_id BIGINT REFERENCES sistema.usuarios(id)
);

CREATE TABLE IF NOT EXISTS sistema.grupos_acesso_policies (
    grupo_id BIGINT NOT NULL REFERENCES sistema.grupos_acesso(id) ON DELETE CASCADE,
    policy_id BIGINT NOT NULL REFERENCES sistema.policies(id) ON DELETE CASCADE,
    PRIMARY KEY (grupo_id, policy_id)
);

-- 1. Cadastrar todas as Policies granulares
INSERT INTO sistema.policies (nome, descricao, criado_por_id)
SELECT v.nome,
       v.descricao,
       (SELECT id FROM sistema.usuarios ORDER BY id LIMIT 1)
FROM (VALUES
    ('VISUALIZAR_DASHBOARD', 'Visualizar Dashboard, indicadores e atividades recentes.'),
    ('VISUALIZAR_ALUNOS', 'Visualizar lista e dados operacionais basicos de alunos.'),
    ('VISUALIZAR_DADOS_PESSOAIS_ALUNOS', 'Visualizar dados pessoais de alunos, responsaveis e familiares (LGPD Art. 5, I).'),
    ('VISUALIZAR_DADOS_SENSIVEIS_ALUNOS', 'Visualizar dados sensiveis de alunos: raca/cor, saude e vivencia social (LGPD Art. 5, II).'),
    ('VISUALIZAR_DADOS_FINANCEIROS_ALUNOS', 'Visualizar dados financeiros e socioeconomicos das familias.'),
    ('CRIAR_ALUNOS', 'Cadastrar novos alunos.'),
    ('EDITAR_ALUNOS', 'Editar dados cadastrais, escolares, sociais e documentos de alunos.'),
    ('INATIVAR_ALUNOS', 'Inativar cadastros de alunos.'),
    ('GERENCIAR_SAUDE_ALUNOS', 'Cadastrar, editar e remover medicacoes e tratamentos de alunos.'),
    ('GERENCIAR_RESPONSAVEIS', 'Cadastrar, editar e remover responsaveis legais e familiares.'),
    ('VISUALIZAR_OFICINAS', 'Visualizar oficinas, turmas, sessoes e listas de presenca.'),
    ('GERENCIAR_OFICINAS', 'Criar e editar oficinas e gerenciar todas as sessoes.'),
    ('INATIVAR_OFICINAS', 'Inativar ou excluir oficinas.'),
    ('MATRICULAR_OFICINAS', 'Matricular e desmatricular alunos em oficinas.'),
    ('CRIAR_E_EDITAR_SESSOES_PROPRIAS', 'Criar novas sessoes de oficina e editar apenas as proprias sessoes.'),
    ('INATIVAR_SESSOES', 'Inativar sessoes de oficina.'),
    ('REGISTRAR_PRESENCAS', 'Registrar presencas e subir listas de presenca em qualquer sessao.'),
    ('REGISTRAR_PRESENCAS_SESSOES_PROPRIAS', 'Registrar presencas e subir listas apenas nas sessoes criadas pelo proprio usuario.'),
    ('VISUALIZAR_FUNCIONARIOS', 'Visualizar funcionarios e voluntarios.'),
    ('GERENCIAR_FUNCIONARIOS', 'Cadastrar, editar e inativar funcionarios e voluntarios.'),
    ('VISUALIZAR_USUARIOS', 'Visualizar usuarios e perfis de acesso.'),
    ('GERENCIAR_USUARIOS', 'Criar, editar, ativar e desativar usuarios do sistema.'),
    ('VISUALIZAR_RELATORIOS', 'Acessar construtor de relatorios, gerar previas e exportar CSV.'),
    ('GERENCIAR_MODELOS_RELATORIOS', 'Salvar, atualizar e excluir modelos personalizados de relatorios.')
) AS v(nome, descricao)
WHERE EXISTS (SELECT 1 FROM sistema.usuarios)
ON CONFLICT (nome) DO UPDATE SET descricao = EXCLUDED.descricao;

-- 2. Cadastrar/atualizar os Perfis (Roles) de negocio
INSERT INTO sistema.grupos_acesso (nome, descricao, criado_por_id)
SELECT v.nome,
       v.descricao,
       (SELECT id FROM sistema.usuarios ORDER BY id LIMIT 1)
FROM (VALUES
    ('ADMIN', 'Administrador - Perfil com todas as permissoes de gestao do sistema.'),
    ('GESTOR', 'Gestor - Gestao completa de alunos, oficinas, funcionarios, usuarios e relatorios.'),
    ('COORDENADOR_PEDAGOGICO', 'Coordenador Pedagogico - Gestao de alunos, oficinas, sessoes, presencas e relatorios.'),
    ('PROFESSOR', 'Professor - Visualizacao basica de alunos, oficinas, sessoes proprias e registro de presencas proprias.'),
    ('ANALISTA_PLANEJAMENTO', 'Analista de Planejamento - Gestao de oficinas, presencas e relatorios.'),
    ('SECRETARIA', 'Secretaria - Cadastro e edicao de alunos, dados LGPD e matricula em oficinas.')
) AS v(nome, descricao)
WHERE EXISTS (SELECT 1 FROM sistema.usuarios)
ON CONFLICT (nome) DO UPDATE SET descricao = EXCLUDED.descricao;

-- 3. Remover vinculos de grupos antigos que eram apenas policies tecnicas (mantendo ADMIN e novas Roles)
DELETE FROM sistema.usuarios_grupos ug
USING sistema.grupos_acesso g
WHERE ug.grupo_id = g.id
  AND g.nome NOT IN ('ADMIN', 'GESTOR', 'COORDENADOR_PEDAGOGICO', 'PROFESSOR', 'ANALISTA_PLANEJAMENTO', 'SECRETARIA');

DELETE FROM sistema.grupos_acesso
WHERE nome NOT IN ('ADMIN', 'GESTOR', 'COORDENADOR_PEDAGOGICO', 'PROFESSOR', 'ANALISTA_PLANEJAMENTO', 'SECRETARIA');

-- 4. Vincular Roles -> Policies conforme matriz confirmada
INSERT INTO sistema.grupos_acesso_policies (grupo_id, policy_id)
SELECT g.id, p.id
FROM (VALUES
    -- ADMIN (mesmas permissoes do GESTOR)
    ('ADMIN', 'VISUALIZAR_DASHBOARD'),
    ('ADMIN', 'VISUALIZAR_ALUNOS'),
    ('ADMIN', 'VISUALIZAR_DADOS_PESSOAIS_ALUNOS'),
    ('ADMIN', 'VISUALIZAR_DADOS_SENSIVEIS_ALUNOS'),
    ('ADMIN', 'VISUALIZAR_DADOS_FINANCEIROS_ALUNOS'),
    ('ADMIN', 'CRIAR_ALUNOS'),
    ('ADMIN', 'EDITAR_ALUNOS'),
    ('ADMIN', 'INATIVAR_ALUNOS'),
    ('ADMIN', 'GERENCIAR_SAUDE_ALUNOS'),
    ('ADMIN', 'GERENCIAR_RESPONSAVEIS'),
    ('ADMIN', 'VISUALIZAR_OFICINAS'),
    ('ADMIN', 'GERENCIAR_OFICINAS'),
    ('ADMIN', 'INATIVAR_OFICINAS'),
    ('ADMIN', 'MATRICULAR_OFICINAS'),
    ('ADMIN', 'CRIAR_E_EDITAR_SESSOES_PROPRIAS'),
    ('ADMIN', 'INATIVAR_SESSOES'),
    ('ADMIN', 'REGISTRAR_PRESENCAS'),
    ('ADMIN', 'VISUALIZAR_FUNCIONARIOS'),
    ('ADMIN', 'GERENCIAR_FUNCIONARIOS'),
    ('ADMIN', 'VISUALIZAR_USUARIOS'),
    ('ADMIN', 'GERENCIAR_USUARIOS'),
    ('ADMIN', 'VISUALIZAR_RELATORIOS'),
    ('ADMIN', 'GERENCIAR_MODELOS_RELATORIOS'),

    -- GESTOR
    ('GESTOR', 'VISUALIZAR_DASHBOARD'),
    ('GESTOR', 'VISUALIZAR_ALUNOS'),
    ('GESTOR', 'VISUALIZAR_DADOS_PESSOAIS_ALUNOS'),
    ('GESTOR', 'VISUALIZAR_DADOS_SENSIVEIS_ALUNOS'),
    ('GESTOR', 'VISUALIZAR_DADOS_FINANCEIROS_ALUNOS'),
    ('GESTOR', 'CRIAR_ALUNOS'),
    ('GESTOR', 'EDITAR_ALUNOS'),
    ('GESTOR', 'INATIVAR_ALUNOS'),
    ('GESTOR', 'GERENCIAR_SAUDE_ALUNOS'),
    ('GESTOR', 'GERENCIAR_RESPONSAVEIS'),
    ('GESTOR', 'VISUALIZAR_OFICINAS'),
    ('GESTOR', 'GERENCIAR_OFICINAS'),
    ('GESTOR', 'INATIVAR_OFICINAS'),
    ('GESTOR', 'MATRICULAR_OFICINAS'),
    ('GESTOR', 'CRIAR_E_EDITAR_SESSOES_PROPRIAS'),
    ('GESTOR', 'INATIVAR_SESSOES'),
    ('GESTOR', 'REGISTRAR_PRESENCAS'),
    ('GESTOR', 'VISUALIZAR_FUNCIONARIOS'),
    ('GESTOR', 'GERENCIAR_FUNCIONARIOS'),
    ('GESTOR', 'VISUALIZAR_USUARIOS'),
    ('GESTOR', 'GERENCIAR_USUARIOS'),
    ('GESTOR', 'VISUALIZAR_RELATORIOS'),
    ('GESTOR', 'GERENCIAR_MODELOS_RELATORIOS'),

    -- COORDENADOR_PEDAGOGICO
    ('COORDENADOR_PEDAGOGICO', 'VISUALIZAR_DASHBOARD'),
    ('COORDENADOR_PEDAGOGICO', 'VISUALIZAR_ALUNOS'),
    ('COORDENADOR_PEDAGOGICO', 'VISUALIZAR_DADOS_PESSOAIS_ALUNOS'),
    ('COORDENADOR_PEDAGOGICO', 'VISUALIZAR_DADOS_SENSIVEIS_ALUNOS'),
    ('COORDENADOR_PEDAGOGICO', 'VISUALIZAR_DADOS_FINANCEIROS_ALUNOS'),
    ('COORDENADOR_PEDAGOGICO', 'CRIAR_ALUNOS'),
    ('COORDENADOR_PEDAGOGICO', 'EDITAR_ALUNOS'),
    ('COORDENADOR_PEDAGOGICO', 'INATIVAR_ALUNOS'),
    ('COORDENADOR_PEDAGOGICO', 'GERENCIAR_SAUDE_ALUNOS'),
    ('COORDENADOR_PEDAGOGICO', 'GERENCIAR_RESPONSAVEIS'),
    ('COORDENADOR_PEDAGOGICO', 'VISUALIZAR_OFICINAS'),
    ('COORDENADOR_PEDAGOGICO', 'GERENCIAR_OFICINAS'),
    ('COORDENADOR_PEDAGOGICO', 'INATIVAR_OFICINAS'),
    ('COORDENADOR_PEDAGOGICO', 'MATRICULAR_OFICINAS'),
    ('COORDENADOR_PEDAGOGICO', 'CRIAR_E_EDITAR_SESSOES_PROPRIAS'),
    ('COORDENADOR_PEDAGOGICO', 'INATIVAR_SESSOES'),
    ('COORDENADOR_PEDAGOGICO', 'REGISTRAR_PRESENCAS'),
    ('COORDENADOR_PEDAGOGICO', 'VISUALIZAR_RELATORIOS'),
    ('COORDENADOR_PEDAGOGICO', 'GERENCIAR_MODELOS_RELATORIOS'),

    -- PROFESSOR
    ('PROFESSOR', 'VISUALIZAR_DASHBOARD'),
    ('PROFESSOR', 'VISUALIZAR_ALUNOS'),
    ('PROFESSOR', 'VISUALIZAR_OFICINAS'),
    ('PROFESSOR', 'CRIAR_E_EDITAR_SESSOES_PROPRIAS'),
    ('PROFESSOR', 'REGISTRAR_PRESENCAS_SESSOES_PROPRIAS'),

    -- ANALISTA_PLANEJAMENTO
    ('ANALISTA_PLANEJAMENTO', 'VISUALIZAR_DASHBOARD'),
    ('ANALISTA_PLANEJAMENTO', 'VISUALIZAR_ALUNOS'),
    ('ANALISTA_PLANEJAMENTO', 'VISUALIZAR_OFICINAS'),
    ('ANALISTA_PLANEJAMENTO', 'GERENCIAR_OFICINAS'),
    ('ANALISTA_PLANEJAMENTO', 'MATRICULAR_OFICINAS'),
    ('ANALISTA_PLANEJAMENTO', 'REGISTRAR_PRESENCAS'),
    ('ANALISTA_PLANEJAMENTO', 'VISUALIZAR_RELATORIOS'),
    ('ANALISTA_PLANEJAMENTO', 'GERENCIAR_MODELOS_RELATORIOS'),

    -- SECRETARIA
    ('SECRETARIA', 'VISUALIZAR_DASHBOARD'),
    ('SECRETARIA', 'VISUALIZAR_ALUNOS'),
    ('SECRETARIA', 'VISUALIZAR_DADOS_PESSOAIS_ALUNOS'),
    ('SECRETARIA', 'VISUALIZAR_DADOS_SENSIVEIS_ALUNOS'),
    ('SECRETARIA', 'VISUALIZAR_DADOS_FINANCEIROS_ALUNOS'),
    ('SECRETARIA', 'CRIAR_ALUNOS'),
    ('SECRETARIA', 'EDITAR_ALUNOS'),
    ('SECRETARIA', 'GERENCIAR_RESPONSAVEIS'),
    ('SECRETARIA', 'VISUALIZAR_OFICINAS'),
    ('SECRETARIA', 'MATRICULAR_OFICINAS')
) AS m(role_name, policy_name)
JOIN sistema.grupos_acesso g ON g.nome = m.role_name
JOIN sistema.policies p ON p.nome = m.policy_name
ON CONFLICT DO NOTHING;
