package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions;

import br.ong.sementesamanha.erp.modules.education.infraestructure.enums.LookupTypeEnum;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnType;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetKey;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.FilterDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ParamType;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class StudentsDatasetProvider implements ReportDatasetProvider {

    private static final String AGE_EXPR =
            "EXTRACT(YEAR FROM AGE(CURRENT_DATE, pf.data_nascimento))";

    private static final String TAKES_MEDICATION_EXPR =
            "EXISTS (SELECT 1 FROM academico.medicamentos_aluno ma WHERE ma.prontuario_id = ps.id)";

    private static final String HAS_MEDICAL_TREATMENT_EXPR =
            "EXISTS (SELECT 1 FROM academico.tratamentos_medicos tm WHERE tm.prontuario_id = ps.id)";

    private static final String FAMILY_INCOME_EXPR =
            "COALESCE((SELECT SUM(mf.renda_mensal) FROM social.membros_familia mf "
            + "WHERE mf.familia_id = fm.id AND mf.ativo = true), 0)";

    private static final String ATTENDANCE_RATE_EXPR =
            "CASE WHEN (SELECT COUNT(*) FROM academico.oficina_matriculas om "
            + "JOIN academico.oficina_sessoes os ON os.oficina_id = om.oficina_id "
            + "WHERE om.aluno_id = a.id AND os.criado_em >= a.data_matricula) = 0 THEN 0 "
            + "ELSE ROUND(("
            + "(SELECT COUNT(*) FROM academico.oficina_presencas op "
            + "JOIN academico.oficina_matriculas om ON om.id = op.matricula_id "
            + "WHERE om.aluno_id = a.id AND op.ativo = true) * 100.0) / "
            + "(SELECT COUNT(*) FROM academico.oficina_matriculas om "
            + "JOIN academico.oficina_sessoes os ON os.oficina_id = om.oficina_id "
            + "WHERE om.aluno_id = a.id AND os.criado_em >= a.data_matricula), 2) END";

    @Override
    public DatasetDefinition getDataset() {
        return new DatasetDefinition(
                DatasetKey.STUDENTS,
                "Estudantes",
                "Dados cadastrais, escolaridade, saúde, família e frequência dos alunos",
                """
                FROM academico.alunos a
                JOIN pessoas.cadastro c ON c.id = a.pessoa_id
                JOIN pessoas.fisicas pf ON pf.pessoa_id = c.id
                LEFT JOIN lookup.sexos sx ON sx.id = pf.sexo_id
                LEFT JOIN lookup.racas rc ON rc.id = pf.raca_id
                LEFT JOIN lookup.origens_inscricao oi ON oi.id = a.origem_inscricao_id
                LEFT JOIN lookup.periodos pe_ong ON pe_ong.id = a.periodo_preferencial_id
                LEFT JOIN pessoas.escolaridade esc ON esc.pessoa_id = c.id
                LEFT JOIN lookup.niveis_ensino ne ON ne.id = esc.nivel_ensino_id
                LEFT JOIN lookup.status_ensino se ON se.id = esc.status_ensino_id
                LEFT JOIN lookup.periodos pe_esc ON pe_esc.id = esc.periodo_id
                LEFT JOIN pessoas.enderecos pe ON pe.id = (SELECT MIN(pe2.id) FROM pessoas.enderecos pe2 WHERE pe2.pessoa_id = c.id)
                LEFT JOIN lookup.ufs uf ON uf.id = pe.uf_id
                LEFT JOIN pessoas.contatos pc ON pc.id = (SELECT MIN(pc2.id) FROM pessoas.contatos pc2 WHERE pc2.pessoa_id = c.id)
                LEFT JOIN academico.prontuarios_saude ps ON ps.id = (SELECT MIN(ps2.id) FROM academico.prontuarios_saude ps2 WHERE ps2.aluno_id = a.id)
                LEFT JOIN academico.condicoes_domiciliares cd ON cd.id = (SELECT MIN(cd2.id) FROM academico.condicoes_domiciliares cd2 WHERE cd2.aluno_id = a.id)
                LEFT JOIN lookup.estados_civis ec ON ec.id = cd.estado_civil_pais_id
                LEFT JOIN social.familias fm ON fm.id = cd.familia_id
                LEFT JOIN lookup.tipos_domicilio td ON td.id = fm.tipo_domicilio_id
                """,
                "nome",
                List.of("id", "nome", "idade", "nivelEnsino", "taxaFrequencia", "celular", "ativo"),
                DatasetDefinition.indexColumns(List.of(
                        new ColumnDefinition("id", "ID", ColumnType.NUMBER, true, "a.id"),
                        new ColumnDefinition("nome", "Nome", ColumnType.STRING, true, "pf.nome"),
                        new ColumnDefinition("dataNascimento", "Data de Nascimento", ColumnType.DATE, true, "pf.data_nascimento"),
                        new ColumnDefinition("idade", "Idade", ColumnType.NUMBER, true, AGE_EXPR),
                        new ColumnDefinition("sexo", "Sexo", ColumnType.STRING, true, "sx.nome"),
                        new ColumnDefinition("raca", "Raça/Cor", ColumnType.STRING, true, "rc.nome"),
                        new ColumnDefinition("origemInscricao", "Origem da Inscrição", ColumnType.STRING, true, "oi.nome"),
                        new ColumnDefinition("periodoOng", "Período na ONG", ColumnType.STRING, true, "pe_ong.nome"),
                        new ColumnDefinition("escola", "Escola", ColumnType.STRING, true, "esc.instituicao_nome"),
                        new ColumnDefinition("nivelEnsino", "Ano Letivo / Nível de Ensino", ColumnType.STRING, true, "ne.nome"),
                        new ColumnDefinition("periodoEscola", "Período Escolar", ColumnType.STRING, true, "pe_esc.nome"),
                        new ColumnDefinition("statusEnsino", "Status Escolar", ColumnType.STRING, true, "se.nome"),
                        new ColumnDefinition("tomaMedicamento", "Toma Medicamento", ColumnType.BOOLEAN, true, TAKES_MEDICATION_EXPR),
                        new ColumnDefinition("fazAcompanhamentoMedico", "Acompanhamento Médico", ColumnType.BOOLEAN, true, HAS_MEDICAL_TREATMENT_EXPR),
                        new ColumnDefinition("rendaFamiliar", "Renda Mensal da Família", ColumnType.NUMBER, true, FAMILY_INCOME_EXPR),
                        new ColumnDefinition("tipoMoradia", "Tipo de Moradia", ColumnType.STRING, true, "td.nome"),
                        new ColumnDefinition("estadoCivilPais", "Estado Civil dos Pais", ColumnType.STRING, true, "ec.nome"),
                        new ColumnDefinition("taxaFrequencia", "Frequência nas Oficinas (%)", ColumnType.NUMBER, true, ATTENDANCE_RATE_EXPR),
                        new ColumnDefinition("bairro", "Bairro", ColumnType.STRING, true, "pe.bairro"),
                        new ColumnDefinition("cidade", "Cidade", ColumnType.STRING, true, "pe.cidade_nome"),
                        new ColumnDefinition("uf", "UF", ColumnType.STRING, true, "uf.sigla"),
                        new ColumnDefinition("celular", "Celular", ColumnType.STRING, false, "pc.celular"),
                        new ColumnDefinition("possuiWhatsapp", "WhatsApp", ColumnType.BOOLEAN, true, "pc.possui_whatsapp"),
                        new ColumnDefinition("dataMatricula", "Data Matrícula", ColumnType.DATE, true, "a.data_matricula"),
                        new ColumnDefinition("ativo", "Ativo", ColumnType.BOOLEAN, true, "a.ativo")
                )),
                DatasetDefinition.indexFilters(List.of(
                        FilterDefinition.stringLikeFilter("nome", "Nome contém", "LOWER(pf.nome) LIKE LOWER(:nome)"),
                        FilterDefinition.numberFilter("idadeMin", "Idade mínima", AGE_EXPR + " >= :idadeMin", ParamType.INTEGER_GTE),
                        FilterDefinition.numberFilter("idadeMax", "Idade máxima", AGE_EXPR + " <= :idadeMax", ParamType.INTEGER_LTE),
                        FilterDefinition.selectFilter("sexoId", "Sexo", LookupTypeEnum.GENDER, "pf.sexo_id = :sexoId"),
                        FilterDefinition.selectFilter("racaId", "Raça/Cor", LookupTypeEnum.RACE, "pf.raca_id = :racaId"),
                        FilterDefinition.selectFilter("origemInscricaoId", "Origem da Inscrição", LookupTypeEnum.REGISTRATION_ORIGIN, "a.origem_inscricao_id = :origemInscricaoId"),
                        FilterDefinition.selectFilter("periodoOngId", "Período na ONG", LookupTypeEnum.PERIOD, "a.periodo_preferencial_id = :periodoOngId"),
                        FilterDefinition.multiSelectFilter("niveisEnsinoIds", "Ano Letivo (Escola)", LookupTypeEnum.EDUCATION_LEVEL, "esc.nivel_ensino_id IN (:niveisEnsinoIds)"),
                        FilterDefinition.selectFilter("periodoEscolaId", "Período Escolar", LookupTypeEnum.PERIOD, "esc.periodo_id = :periodoEscolaId"),
                        FilterDefinition.booleanFilter("tomaMedicamento", "Toma Medicamento", TAKES_MEDICATION_EXPR + " = :tomaMedicamento"),
                        FilterDefinition.booleanFilter("fazAcompanhamentoMedico", "Faz Acompanhamento Médico", HAS_MEDICAL_TREATMENT_EXPR + " = :fazAcompanhamentoMedico"),
                        FilterDefinition.numberFilter("rendaFamiliarMin", "Renda Familiar mínima", FAMILY_INCOME_EXPR + " >= :rendaFamiliarMin", ParamType.DECIMAL_GTE),
                        FilterDefinition.numberFilter("rendaFamiliarMax", "Renda Familiar máxima", FAMILY_INCOME_EXPR + " <= :rendaFamiliarMax", ParamType.DECIMAL_LTE),
                        FilterDefinition.selectFilter("tipoMoradiaId", "Tipo de Moradia", LookupTypeEnum.DOMICILE_TYPE, "fm.tipo_domicilio_id = :tipoMoradiaId"),
                        FilterDefinition.selectFilter("estadoCivilPaisId", "Estado Civil dos Pais", LookupTypeEnum.MARITAL_STATUS, "cd.estado_civil_pais_id = :estadoCivilPaisId"),
                        FilterDefinition.numberFilter("taxaFrequenciaMin", "Frequência mínima (%)", ATTENDANCE_RATE_EXPR + " >= :taxaFrequenciaMin", ParamType.DECIMAL_GTE),
                        FilterDefinition.numberFilter("taxaFrequenciaMax", "Frequência máxima (%)", ATTENDANCE_RATE_EXPR + " <= :taxaFrequenciaMax", ParamType.DECIMAL_LTE),
                        FilterDefinition.stringLikeFilter("bairro", "Bairro contém", "LOWER(pe.bairro) LIKE LOWER(:bairro)"),
                        FilterDefinition.booleanFilter("ativo", "Ativo", "a.ativo = :ativo"),
                        FilterDefinition.dateFilter("dataMatriculaInicio", "Matrícula a partir de", "a.data_matricula >= :dataMatriculaInicio", ParamType.DATE_FROM),
                        FilterDefinition.dateFilter("dataMatriculaFim", "Matrícula até", "a.data_matricula <= :dataMatriculaFim", ParamType.DATE_TO)
                ))
        );
    }
}
