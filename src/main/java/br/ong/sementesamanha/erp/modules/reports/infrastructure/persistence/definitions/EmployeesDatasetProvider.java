package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions;

import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnType;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetKey;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.FilterDefinition;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class EmployeesDatasetProvider implements ReportDatasetProvider {

    @Override
    public DatasetDefinition getDataset() {
        return new DatasetDefinition(
                DatasetKey.EMPLOYEES,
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
                DatasetDefinition.indexColumns(List.of(
                        new ColumnDefinition("id", "ID", ColumnType.NUMBER, true, "f.id"),
                        new ColumnDefinition("nome", "Nome", ColumnType.STRING, true, "pf.nome"),
                        new ColumnDefinition("cargo", "Cargo", ColumnType.STRING, true, "cg.nome"),
                        new ColumnDefinition("dataNascimento", "Data de Nascimento", ColumnType.DATE, true, "pf.data_nascimento"),
                        new ColumnDefinition("email", "E-mail", ColumnType.STRING, false, "pc.email"),
                        new ColumnDefinition("celular", "Celular", ColumnType.STRING, false, "pc.celular"),
                        new ColumnDefinition("criadoEm", "Cadastrado em", ColumnType.DATE, true, "f.criado_em")
                )),
                DatasetDefinition.indexFilters(List.of(
                        FilterDefinition.stringLikeFilter("nome", "Nome contém", "LOWER(pf.nome) LIKE LOWER(:nome)"),
                        FilterDefinition.stringLikeFilter("cargo", "Cargo contém", "LOWER(cg.nome) LIKE LOWER(:cargo)")
                ))
        );
    }
}
