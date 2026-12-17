package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.ReportDatasetProvider;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ReportCatalog {

    private final Map<String, DatasetDefinition> datasets;

    public ReportCatalog(List<ReportDatasetProvider> providers) {
        Map<String, DatasetDefinition> indexed = new LinkedHashMap<>();
        providers.stream()
                .map(ReportDatasetProvider::getDataset)
                .sorted(Comparator.comparingInt(dataset -> dataset.datasetKey().ordinal()))
                .forEach(dataset -> indexed.put(dataset.key(), dataset));
        this.datasets = Collections.unmodifiableMap(indexed);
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
}
