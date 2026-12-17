package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions;

import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnType;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetKey;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.FilterDefinition;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class FamiliesDatasetProvider implements ReportDatasetProvider {

    @Override
    public DatasetDefinition getDataset() {
        return new DatasetDefinition(
                DatasetKey.FAMILIES,
                "Famílias (Assistência Social)",
                "Famílias acompanhadas, composição, renda e última visita domiciliar",
                """
                FROM social.familias fm
                LEFT JOIN lookup.tipos_domicilio td ON td.id = fm.tipo_domicilio_id
                """,
                "id",
                List.of("id", "tipoDomicilio", "crasReferencia", "totalMembros", "rendaTotal", "ultimaVisita"),
                DatasetDefinition.indexColumns(List.of(
                        new ColumnDefinition("id", "ID", ColumnType.NUMBER, true, "fm.id"),
                        new ColumnDefinition("tipoDomicilio", "Tipo de Domicílio", ColumnType.STRING, true, "td.nome"),
                        new ColumnDefinition("crasReferencia", "CRAS de Referência", ColumnType.STRING, true, "fm.cras_referencia"),
                        new ColumnDefinition("totalMembros", "Membros Ativos", ColumnType.NUMBER, true, "(SELECT COUNT(*) FROM social.membros_familia mf WHERE mf.familia_id = fm.id AND mf.ativo = true)"),
                        new ColumnDefinition("rendaTotal", "Renda Familiar Total", ColumnType.NUMBER, true, "COALESCE((SELECT SUM(mf.renda_mensal) FROM social.membros_familia mf WHERE mf.familia_id = fm.id AND mf.ativo = true), 0)"),
                        new ColumnDefinition("ultimaVisita", "Última Visita", ColumnType.DATE, true, "(SELECT MAX(vd.data_visita) FROM social.visitas_domiciliares vd WHERE vd.familia_id = fm.id)"),
                        new ColumnDefinition("dataVencimentoInfo", "Vencimento Cadastro", ColumnType.DATE, true, "fm.data_vencimento_info")
                )),
                DatasetDefinition.indexFilters(List.of(
                        FilterDefinition.stringLikeFilter("crasReferencia", "CRAS contém", "LOWER(fm.cras_referencia) LIKE LOWER(:crasReferencia)")
                ))
        );
    }
}
