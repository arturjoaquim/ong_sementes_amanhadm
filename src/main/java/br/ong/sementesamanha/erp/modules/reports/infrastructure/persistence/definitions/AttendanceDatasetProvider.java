package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions;

import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnType;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetKey;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.FilterDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ParamType;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AttendanceDatasetProvider implements ReportDatasetProvider {

    @Override
    public DatasetDefinition getDataset() {
        return new DatasetDefinition(
                DatasetKey.ATTENDANCE,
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
                DatasetDefinition.indexColumns(List.of(
                        new ColumnDefinition("id", "ID", ColumnType.NUMBER, true, "op.id"),
                        new ColumnDefinition("dataSessao", "Data da Sessão", ColumnType.DATE, true, "os.criado_em"),
                        new ColumnDefinition("oficinaNome", "Oficina", ColumnType.STRING, true, "o.nome_oficina"),
                        new ColumnDefinition("descricaoSessao", "Tema / Descrição", ColumnType.STRING, false, "os.descricao"),
                        new ColumnDefinition("alunoNome", "Estudante", ColumnType.STRING, true, "pf.nome"),
                        new ColumnDefinition("presente", "Presente", ColumnType.BOOLEAN, true, "op.ativo")
                )),
                DatasetDefinition.indexFilters(List.of(
                        FilterDefinition.stringLikeFilter("oficinaNome", "Oficina contém", "LOWER(o.nome_oficina) LIKE LOWER(:oficinaNome)"),
                        FilterDefinition.stringLikeFilter("alunoNome", "Estudante contém", "LOWER(pf.nome) LIKE LOWER(:alunoNome)"),
                        FilterDefinition.booleanFilter("presente", "Presente", "op.ativo = :presente"),
                        FilterDefinition.dateFilter("dataInicio", "Sessão a partir de", "CAST(os.criado_em AS DATE) >= :dataInicio", ParamType.DATE_FROM),
                        FilterDefinition.dateFilter("dataFim", "Sessão até", "CAST(os.criado_em AS DATE) <= :dataFim", ParamType.DATE_TO)
                ))
        );
    }
}
