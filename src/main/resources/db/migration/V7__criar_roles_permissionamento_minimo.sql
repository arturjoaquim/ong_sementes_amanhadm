-- Migration V6: Cria catalogo de roles de permissionamento minimo em portugues
-- e adiciona suporte a inativacao logica de sessoes de oficinas.

ALTER TABLE academico.oficina_sessoes
    ADD COLUMN IF NOT EXISTS ativo BOOLEAN NOT NULL DEFAULT TRUE;

INSERT INTO sistema.grupos_acesso (nome, descricao, criado_por_id)
SELECT v.nome,
       v.descricao,
       (SELECT id FROM sistema.usuarios ORDER BY id LIMIT 1)
FROM (VALUES
    ('ADMIN', 'Administrador - Gestao de usuarios e atribuicao de roles.'),
    ('VISUALIZAR_DASHBOARD', 'Visualizar Dashboard - Acesso aos indicadores, graficos de distribuicao e atividades recentes.'),
    ('VISUALIZAR_ALUNOS', 'Visualizar Alunos (Basico) - Consultar lista e dados operacionais basicos do aluno (nome, periodo, escolaridade e oficinas), sem expor dados pessoais restritos, sensiveis ou financeiros.'),
    ('VISUALIZAR_DADOS_PESSOAIS_ALUNOS', 'Visualizar Dados Pessoais (LGPD Art. 5, I) - Consultar CPF, RG, certidao, NIS, data de nascimento, naturalidade, filiacao, endereco e telefone de alunos, responsaveis e familiares.'),
    ('VISUALIZAR_DADOS_SENSIVEIS_ALUNOS', 'Visualizar Dados Sensiveis (LGPD Art. 5, II) - Consultar raca/cor, dados de saude (UBS, medicacoes, tratamentos) e avaliacao/vivencia sociofamiliar.'),
    ('VISUALIZAR_DADOS_FINANCEIROS_ALUNOS', 'Visualizar Dados Financeiros - Consultar informacoes financeiras e socioeconomicas de alunos e familias.'),
    ('CRIAR_ALUNOS', 'Cadastrar Alunos - Criar novos cadastros de alunos.'),
    ('EDITAR_ALUNOS', 'Editar Alunos - Atualizar dados cadastrais, escolares, sociais e documentos dos alunos.'),
    ('INATIVAR_ALUNOS', 'Inativar Alunos - Inativar e arquivar cadastros de alunos.'),
    ('GERENCIAR_SAUDE_ALUNOS', 'Gerenciar Saude dos Alunos - Cadastrar, editar e remover medicacoes e tratamentos.'),
    ('GERENCIAR_RESPONSAVEIS', 'Gerenciar Responsaveis e Familiares - Cadastrar, vincular, editar e remover responsaveis legais e membros familiares.'),
    ('VISUALIZAR_OFICINAS', 'Visualizar Oficinas - Consultar oficinas, turmas, sessoes e listas de presenca.'),
    ('GERENCIAR_OFICINAS', 'Gerenciar Oficinas - Criar e editar oficinas e gerenciar matriculas de alunos.'),
    ('CRIAR_E_EDITAR_SESSOES_PROPRIAS', 'Criar e Editar Sessoes Proprias - Criar novas sessoes de oficina e editar apenas as sessoes criadas pelo proprio usuario, sem permissao para inativar/apagar.'),
    ('INATIVAR_SESSOES', 'Inativar Sessoes - Inativar ou excluir sessoes de oficina (uso restrito a coordenacao/gestao).'),
    ('REGISTRAR_PRESENCAS', 'Registrar Presencas - Realizar a chamada e registrar frequencia em sessoes de oficinas.'),
    ('VISUALIZAR_FUNCIONARIOS', 'Visualizar Funcionarios - Consultar lista e detalhes de funcionarios e voluntarios.'),
    ('GERENCIAR_FUNCIONARIOS', 'Gerenciar Funcionarios - Cadastrar, editar e remover funcionarios e voluntarios.'),
    ('VISUALIZAR_RELATORIOS', 'Visualizar e Exportar Relatorios - Acessar o construtor de relatorios, gerar previas e exportar CSV respeitando permissoes LGPD.'),
    ('GERENCIAR_MODELOS_RELATORIOS', 'Gerenciar Modelos de Relatorios - Salvar, atualizar e excluir modelos personalizados de relatorios.')
) AS v(nome, descricao)
WHERE EXISTS (SELECT 1 FROM sistema.usuarios)
ON CONFLICT (nome) DO UPDATE SET descricao = EXCLUDED.descricao;
