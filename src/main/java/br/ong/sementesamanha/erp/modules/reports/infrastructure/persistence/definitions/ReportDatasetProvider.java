package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions;

import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;

public interface ReportDatasetProvider {

    DatasetDefinition getDataset();
}
