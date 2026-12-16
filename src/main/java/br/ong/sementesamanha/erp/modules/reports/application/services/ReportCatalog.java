package br.ong.sementesamanha.erp.modules.reports.application.services;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ColumnMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.DatasetMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.FilterMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.FilterOptionDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportMetadataDTO;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ReportCatalog {

    public enum ParamType {
        STRING_LIKE,
        BOOLEAN,
        DATE_FROM,
        DATE_TO,
        LONG_EXACT
    }

    public record ColumnDefinition(
            String key,
            String label,
            String type,
            boolean sortable,
            String sqlExpression
    ) {
        public ColumnMetadataDTO toMetadata() {
            return new ColumnMetadataDTO(key, label, type, sortable);
        }
    }

    public record FilterDefinition(
            String key,
            String label,
            String type,
            List<FilterOptionDTO> options,
            String sqlPredicate,
            ParamType paramType
    ) {
        public FilterMetadataDTO toMetadata() {
            return new FilterMetadataDTO(key, label, type, options);
        }
    }

    public record DatasetDefinition(
            String key,
            String label,
            String description,
            String fromClause,
            String defaultSortColumn,
            List<String> defaultColumns,
            Map<String, ColumnDefinition> columns,
            Map<String, FilterDefinition> filters
    ) {
        public DatasetMetadataDTO toMetadata() {
            return new DatasetMetadataDTO(
                    key,
                    label,
                    description,
                    defaultColumns,
                    columns.values().stream().map(ColumnDefinition::toMetadata).toList(),
                    filters.values().stream().map(FilterDefinition::toMetadata).toList()
            );
        }
    }

    private static final List<FilterOptionDTO> BOOLEAN_OPTIONS = List.of(
            new FilterOptionDTO("true", "Sim"),
            new FilterOptionDTO("false", "Não")
    );

    private final Map<String, DatasetDefinition> datasets;

    public ReportCatalog() {
        Map<String, DatasetDefinition> map = new LinkedHashMap<>();
        register(map, buildStudentsDataset());
        register(map, buildWorkshopsDataset());
        register(map, buildAttendanceDataset());
        register(map, buildEmployeesDataset());
        register(map, buildFamiliesDataset());
        this.datasets = Collections.unmodifiableMap(map);
    }

    private static void register(Map<String, DatasetDefinition> map, DatasetDefinition dataset) {
        map.put(dataset.key(), dataset);
    }

    public DatasetDefinition getDataset(String datasetKey) {
        if (datasetKey == null || !datasets.containsKey(datasetKey)) {
            throw new IllegalArgumentException("Dataset de relatório inválido: " + datasetKey);
        }
        return datasets.get(datasetKey);
    }

    public ReportMetadataDTO getMetadata() {
        return new ReportMetadataDTO(
                datasets.values().stream().map(DatasetDefinition::toMetadata).toList()
        );
    }

    private static Map<String, ColumnDefinition> indexColumns(List<ColumnDefinition> defs) {
        Map<String, ColumnDefinition> map = new LinkedHashMap<>();
        for (ColumnDefinition def : defs) {
            map.put(def.key(), def);
        }
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, FilterDefinition> indexFilters(List<FilterDefinition> defs) {
        Map<String, FilterDefinition> map = new LinkedHashMap<>();
        for (FilterDefinition def : defs) {
            map.put(def.key(), def);
        }
        return Collections.unmodifiableMap(map);
    }

    private DatasetDefinition buildStudentsDataset() {
        return new DatasetDefinition(
                "STUDENTS",
                "Estudantes",
                "Dados cadastrais, escolaridade, contato e endereço dos alunos",
                """
                FROM academico.alunos a
                JOIN pessoas.cadastro c ON c.id = a.pessoa_id
                JOIN pessoas.fisicas pf ON pf.pessoa_id = c.id
                LEFT JOIN lookup.sexos sx ON sx.id = pf.sexo_id
                LEFT JOIN lookup.racas rc ON rc.id = pf.raca_id
                LEFT JOIN pessoas.escolaridade esc ON esc.pessoa_id = c.id
                LEFT JOIN lookup.niveis_ensino ne ON ne.id = esc.nivel_ensino_id
                LEFT JOIN lookup.status_ensino se ON se.id = esc.status_ensino_id
                LEFT JOIN pessoas.enderecos pe ON pe.id = (SELECT MIN(pe2.id) FROM pessoas.enderecos pe2 WHERE pe2.pessoa_id = c.id)
                LEFT JOIN pessoas.contatos pc ON pc.id = (SELECT MIN(pc2.id) FROM pessoas.contatos pc2 WHERE pc2.pessoa_id = c.id)
                """,
                "nome",
                List.of("id", "nome", "dataNascimento", "nivelEnsino", "celular", "ativo"),
                indexColumns(List.of(
                        new ColumnDefinition("id", "ID", "NUMBER", true, "a.id"),
                        new ColumnDefinition("nome", "Nome", "STRING", true, "pf.nome"),
                        new ColumnDefinition("dataNascimento", "Data de Nascimento", "DATE", true, "pf.data_nascimento"),
                        new ColumnDefinition("sexo", "Sexo", "STRING", true, "sx.nome"),
                        new ColumnDefinition("raca", "Raça/Cor", "STRING", true, "rc.nome"),
                        new ColumnDefinition("escola", "Escola", "STRING", true, "esc.instituicao_nome"),
                        new ColumnDefinition("nivelEnsino", "Nível de Ensino", "STRING", true, "ne.nome"),
                        new ColumnDefinition("statusEnsino", "Status Escolar", "STRING", true, "se.nome"),
                        new ColumnDefinition("bairro", "Bairro", "STRING", true, "pe.bairro"),
                        new ColumnDefinition("cidade", "Cidade", "STRING", true, "pe.cidade_nome"),
                        new ColumnDefinition("celular", "Celular", "STRING", false, "pc.celular"),
                        new ColumnDefinition("possuiWhatsapp", "WhatsApp", "BOOLEAN", true, "pc.possui_whatsapp"),
                        new ColumnDefinition("dataMatricula", "Data Matrícula", "DATE", true, "a.data_matricula"),
                        new ColumnDefinition("ativo", "Ativo", "BOOLEAN", true, "a.ativo")
                )),
                indexFilters(List.of(
                        new FilterDefinition("nome", "Nome contém", "STRING", List.of(), "LOWER(pf.nome) LIKE LOWER(:nome)", ParamType.STRING_LIKE),
                        new FilterDefinition("bairro", "Bairro contém", "STRING", List.of(), "LOWER(pe.bairro) LIKE LOWER(:bairro)", ParamType.STRING_LIKE),
                        new FilterDefinition("ativo", "Ativo", "BOOLEAN", BOOLEAN_OPTIONS, "a.ativo = :ativo", ParamType.BOOLEAN),
                        new FilterDefinition("dataMatriculaInicio", "Matrícula a partir de", "DATE", List.of(), "a.data_matricula >= :dataMatriculaInicio", ParamType.DATE_FROM),
                        new FilterDefinition("dataMatriculaFim", "Matrícula até", "DATE", List.of(), "a.data_matricula <= :dataMatriculaFim", ParamType.DATE_TO)
                ))
        );
    }

    private DatasetDefinition buildWorkshopsDataset() {
        return new DatasetDefinition(
                "WORKSHOPS",
                "Oficinas",
                "Oficinas oferecidas, capacidade e ocupação de vagas",
                "FROM academico.oficinas o",
                "nome",
                List.of("id", "nome", "maximoParticipantes", "totalMatriculados", "vagasDisponiveis", "ativo"),
                indexColumns(List.of(
                        new ColumnDefinition("id", "ID", "NUMBER", true, "o.id"),
                        new ColumnDefinition("nome", "Nome da Oficina", "STRING", true, "o.nome_oficina"),
                        new ColumnDefinition("maximoParticipantes", "Limite de Vagas", "NUMBER", true, "o.maximo_participantes"),
                        new ColumnDefinition("totalMatriculados", "Matriculados Ativos", "NUMBER", true, "(SELECT COUNT(*) FROM academico.oficina_matriculas m WHERE m.oficina_id = o.id AND m.ativo = true)"),
                        new ColumnDefinition("vagasDisponiveis", "Vagas Disponíveis", "NUMBER", true, "(o.maximo_participantes - (SELECT COUNT(*) FROM academico.oficina_matriculas m WHERE m.oficina_id = o.id AND m.ativo = true))"),
                        new ColumnDefinition("ativo", "Ativa", "BOOLEAN", true, "o.ativo"),
                        new ColumnDefinition("criadoEm", "Criada em", "DATE", true, "o.criado_em")
                )),
                indexFilters(List.of(
                        new FilterDefinition("nome", "Nome da Oficina contém", "STRING", List.of(), "LOWER(o.nome_oficina) LIKE LOWER(:nome)", ParamType.STRING_LIKE),
                        new FilterDefinition("ativo", "Ativa", "BOOLEAN", BOOLEAN_OPTIONS, "o.ativo = :ativo", ParamType.BOOLEAN)
                ))
        );
    }

    private DatasetDefinition buildAttendanceDataset() {
        return new DatasetDefinition(
                "ATTENDANCE",
                "Frequência em Oficinas",
                "Registro de presenças e faltas por sessão de oficina",
                """
                FROM academico.oficina_presencas op
                JOIN academico.oficina_sessoes os ON os.id = op.sessao_oficina_id
                JOIN academico.oficinas o ON o.id = os.oficina_id
                JOIN academico.oficina_matriculas om ON om.id = op.matricula_id
                JOIN academico.alunos a ON a.id = om.aluno_id
                JOIN pessoas.fisicas pf ON pf.pessoa_id = a.pessoa_id
                """,
                "dataSessao",
                List.of("dataSessao", "oficinaNome", "alunoNome", "presente"),
                indexColumns(List.of(
                        new ColumnDefinition("id", "ID", "NUMBER", true, "op.id"),
                        new ColumnDefinition("dataSessao", "Data da Sessão", "DATE", true, "os.criado_em"),
                        new ColumnDefinition("oficinaNome", "Oficina", "STRING", true, "o.nome_oficina"),
                        new ColumnDefinition("descricaoSessao", "Tema / Descrição", "STRING", false, "os.descricao"),
                        new ColumnDefinition("alunoNome", "Estudante", "STRING", true, "pf.nome"),
                        new ColumnDefinition("presente", "Presente", "BOOLEAN", true, "op.ativo")
                )),
                indexFilters(List.of(
                        new FilterDefinition("oficinaNome", "Oficina contém", "STRING", List.of(), "LOWER(o.nome_oficina) LIKE LOWER(:oficinaNome)", ParamType.STRING_LIKE),
                        new FilterDefinition("alunoNome", "Estudante contém", "STRING", List.of(), "LOWER(pf.nome) LIKE LOWER(:alunoNome)", ParamType.STRING_LIKE),
                        new FilterDefinition("presente", "Presente", "BOOLEAN", BOOLEAN_OPTIONS, "op.ativo = :presente", ParamType.BOOLEAN),
                        new FilterDefinition("dataInicio", "Sessão a partir de", "DATE", List.of(), "CAST(os.criado_em AS DATE) >= :dataInicio", ParamType.DATE_FROM),
                        new FilterDefinition("dataFim", "Sessão até", "DATE", List.of(), "CAST(os.criado_em AS DATE) <= :dataFim", ParamType.DATE_TO)
                ))
        );
    }

    private DatasetDefinition buildEmployeesDataset() {
        return new DatasetDefinition(
                "EMPLOYEES",
                "Funcionários",
                "Colaboradores e educadores cadastrados na instituição",
                """
                FROM rh.funcionarios f
                JOIN pessoas.fisicas pf ON pf.pessoa_id = f.pessoa_id
                LEFT JOIN lookup.cargos cg ON cg.id = f.cargo_id
                LEFT JOIN pessoas.contatos pc ON pc.id = (SELECT MIN(pc2.id) FROM pessoas.contatos pc2 WHERE pc2.pessoa_id = f.pessoa_id)
                """,
                "nome",
                List.of("id", "nome", "cargo", "celular", "email"),
                indexColumns(List.of(
                        new ColumnDefinition("id", "ID", "NUMBER", true, "f.id"),
                        new ColumnDefinition("nome", "Nome", "STRING", true, "pf.nome"),
                        new ColumnDefinition("cargo", "Cargo", "STRING", true, "cg.nome"),
                        new ColumnDefinition("dataNascimento", "Data de Nascimento", "DATE", true, "pf.data_nascimento"),
                        new ColumnDefinition("email", "E-mail", "STRING", false, "pc.email"),
                        new ColumnDefinition("celular", "Celular", "STRING", false, "pc.celular"),
                        new ColumnDefinition("criadoEm", "Cadastrado em", "DATE", true, "f.criado_em")
                )),
                indexFilters(List.of(
                        new FilterDefinition("nome", "Nome contém", "STRING", List.of(), "LOWER(pf.nome) LIKE LOWER(:nome)", ParamType.STRING_LIKE),
                        new FilterDefinition("cargo", "Cargo contém", "STRING", List.of(), "LOWER(cg.nome) LIKE LOWER(:cargo)", ParamType.STRING_LIKE)
                ))
        );
    }

    private DatasetDefinition buildFamiliesDataset() {
        return new DatasetDefinition(
                "FAMILIES",
                "Famílias (Assistência Social)",
                "Famílias acompanhadas, composição, renda e última visita domiciliar",
                """
                FROM social.familias fm
                LEFT JOIN lookup.tipos_domicilio td ON td.id = fm.tipo_domicilio_id
                """,
                "id",
                List.of("id", "tipoDomicilio", "crasReferencia", "totalMembros", "rendaTotal", "ultimaVisita"),
                indexColumns(List.of(
                        new ColumnDefinition("id", "ID", "NUMBER", true, "fm.id"),
                        new ColumnDefinition("tipoDomicilio", "Tipo de Domicílio", "STRING", true, "td.nome"),
                        new ColumnDefinition("crasReferencia", "CRAS de Referência", "STRING", true, "fm.cras_referencia"),
                        new ColumnDefinition("totalMembros", "Membros Ativos", "NUMBER", true, "(SELECT COUNT(*) FROM social.membros_familia mf WHERE mf.familia_id = fm.id AND mf.ativo = true)"),
                        new ColumnDefinition("rendaTotal", "Renda Familiar Total", "NUMBER", true, "COALESCE((SELECT SUM(mf.renda_mensal) FROM social.membros_familia mf WHERE mf.familia_id = fm.id AND mf.ativo = true), 0)"),
                        new ColumnDefinition("ultimaVisita", "Última Visita", "DATE", true, "(SELECT MAX(vd.data_visita) FROM social.visitas_domiciliares vd WHERE vd.familia_id = fm.id)"),
                        new ColumnDefinition("dataVencimentoInfo", "Vencimento Cadastro", "DATE", true, "fm.data_vencimento_info")
                )),
                indexFilters(List.of(
                        new FilterDefinition("crasReferencia", "CRAS contém", "STRING", List.of(), "LOWER(fm.cras_referencia) LIKE LOWER(:crasReferencia)", ParamType.STRING_LIKE)
                ))
        );
    }
}
