package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions;

import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnType;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetKey;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.FilterDefinition;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class WorkshopsDatasetProvider implements ReportDatasetProvider {

    @Override
    public DatasetDefinition getDataset() {
        return new DatasetDefinition(
                DatasetKey.WORKSHOPS,
                "Oficinas",
                "Oficinas oferecidas, capacidade e ocupação de vagas",
                "FROM academico.oficinas o",
                "nome",
                List.of("id", "nome", "maximoParticipantes", "totalMatriculados", "vagasDisponiveis", "ativo"),
                DatasetDefinition.indexColumns(List.of(
                        new ColumnDefinition("id", "ID", ColumnType.NUMBER, true, "o.id"),
                        new ColumnDefinition("nome", "Nome da Oficina", ColumnType.STRING, true, "o.nome_oficina"),
                        new ColumnDefinition("maximoParticipantes", "Limite de Vagas", ColumnType.NUMBER, true, "o.maximo_participantes"),
                        new ColumnDefinition("totalMatriculados", "Matriculados Ativos", ColumnType.NUMBER, true, "(SELECT COUNT(*) FROM academico.oficina_matriculas m WHERE m.oficina_id = o.id AND m.ativo = true)"),
                        new ColumnDefinition("vagasDisponiveis", "Vagas Disponíveis", ColumnType.NUMBER, true, "(o.maximo_participantes - (SELECT COUNT(*) FROM academico.oficina_matriculas m WHERE m.oficina_id = o.id AND m.ativo = true))"),
                        new ColumnDefinition("ativo", "Ativa", ColumnType.BOOLEAN, true, "o.ativo"),
                        new ColumnDefinition("criadoEm", "Criada em", ColumnType.DATE, true, "o.criado_em")
                )),
                DatasetDefinition.indexFilters(List.of(
                        FilterDefinition.stringLikeFilter("nome", "Nome da Oficina contém", "LOWER(o.nome_oficina) LIKE LOWER(:nome)"),
                        FilterDefinition.booleanFilter("ativo", "Ativa", "o.ativo = :ativo")
                ))
        );
    }
}
