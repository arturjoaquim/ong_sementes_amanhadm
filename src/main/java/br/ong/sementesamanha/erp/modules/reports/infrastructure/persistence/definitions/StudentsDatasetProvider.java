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
public class StudentsDatasetProvider implements ReportDatasetProvider {

    @Override
    public DatasetDefinition getDataset() {
        return new DatasetDefinition(
                DatasetKey.STUDENTS,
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
                DatasetDefinition.indexColumns(List.of(
                        new ColumnDefinition("id", "ID", ColumnType.NUMBER, true, "a.id"),
                        new ColumnDefinition("nome", "Nome", ColumnType.STRING, true, "pf.nome"),
                        new ColumnDefinition("dataNascimento", "Data de Nascimento", ColumnType.DATE, true, "pf.data_nascimento"),
                        new ColumnDefinition("sexo", "Sexo", ColumnType.STRING, true, "sx.nome"),
                        new ColumnDefinition("raca", "Raça/Cor", ColumnType.STRING, true, "rc.nome"),
                        new ColumnDefinition("escola", "Escola", ColumnType.STRING, true, "esc.instituicao_nome"),
                        new ColumnDefinition("nivelEnsino", "Nível de Ensino", ColumnType.STRING, true, "ne.nome"),
                        new ColumnDefinition("statusEnsino", "Status Escolar", ColumnType.STRING, true, "se.nome"),
                        new ColumnDefinition("bairro", "Bairro", ColumnType.STRING, true, "pe.bairro"),
                        new ColumnDefinition("cidade", "Cidade", ColumnType.STRING, true, "pe.cidade_nome"),
                        new ColumnDefinition("celular", "Celular", ColumnType.STRING, false, "pc.celular"),
                        new ColumnDefinition("possuiWhatsapp", "WhatsApp", ColumnType.BOOLEAN, true, "pc.possui_whatsapp"),
                        new ColumnDefinition("dataMatricula", "Data Matrícula", ColumnType.DATE, true, "a.data_matricula"),
                        new ColumnDefinition("ativo", "Ativo", ColumnType.BOOLEAN, true, "a.ativo")
                )),
                DatasetDefinition.indexFilters(List.of(
                        FilterDefinition.stringLikeFilter("nome", "Nome contém", "LOWER(pf.nome) LIKE LOWER(:nome)"),
                        FilterDefinition.stringLikeFilter("bairro", "Bairro contém", "LOWER(pe.bairro) LIKE LOWER(:bairro)"),
                        FilterDefinition.booleanFilter("ativo", "Ativo", "a.ativo = :ativo"),
                        FilterDefinition.dateFilter("dataMatriculaInicio", "Matrícula a partir de", "a.data_matricula >= :dataMatriculaInicio", ParamType.DATE_FROM),
                        FilterDefinition.dateFilter("dataMatriculaFim", "Matrícula até", "a.data_matricula <= :dataMatriculaFim", ParamType.DATE_TO)
                ))
        );
    }
}
