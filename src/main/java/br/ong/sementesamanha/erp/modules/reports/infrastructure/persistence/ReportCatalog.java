package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence;

import br.ong.sementesamanha.erp.modules.education.infraestructure.enums.LookupTypeEnum;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.jdbc.LookupJdbcRepository;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.FilterOptionDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.application.services.ReportPermissionPolicy;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.ReportDatasetProvider;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ReportCatalog {

    private final Map<String, DatasetDefinition> datasets;
    private final LookupJdbcRepository lookupJdbcRepository;

    public ReportCatalog(List<ReportDatasetProvider> providers) {
        this(providers, null);
    }

    @Autowired
    public ReportCatalog(
            List<ReportDatasetProvider> providers,
            ObjectProvider<LookupJdbcRepository> lookupRepositoryProvider
    ) {
        Map<String, DatasetDefinition> indexed = new LinkedHashMap<>();
        providers.stream()
                .map(ReportDatasetProvider::getDataset)
                .sorted(Comparator.comparingInt(dataset -> dataset.datasetKey().ordinal()))
                .forEach(dataset -> indexed.put(dataset.key(), dataset));
        this.datasets = Collections.unmodifiableMap(indexed);
        this.lookupJdbcRepository = lookupRepositoryProvider != null ? lookupRepositoryProvider.getIfAvailable() : null;
    }

    public DatasetDefinition getDataset(String datasetKey) {
        if (datasetKey == null || !datasets.containsKey(datasetKey)) {
            throw new IllegalArgumentException("Dataset de relatório inválido: " + datasetKey);
        }
        return datasets.get(datasetKey);
    }

    public ReportMetadataDTO getMetadata() {
        Map<LookupTypeEnum, List<FilterOptionDTO>> lookupCache = new EnumMap<>(LookupTypeEnum.class);
        return new ReportMetadataDTO(
                datasets.values().stream()
                        .filter(dataset -> ReportPermissionPolicy.canAccessDataset(dataset.datasetKey()))
                        .map(dataset -> ReportPermissionPolicy.filterMetadata(
                                dataset.datasetKey(),
                                dataset.toMetadata(type -> resolveLookupOptions(type, lookupCache))
                        ))
                        .toList()
        );
    }

    private List<FilterOptionDTO> resolveLookupOptions(
            LookupTypeEnum lookupType,
            Map<LookupTypeEnum, List<FilterOptionDTO>> cache
    ) {
        if (lookupJdbcRepository == null) {
            return List.of();
        }
        return cache.computeIfAbsent(lookupType, type ->
                lookupJdbcRepository.findAll(type).stream()
                        .map(item -> new FilterOptionDTO(String.valueOf(item.getId()), item.getName()))
                        .toList()
        );
    }
}
