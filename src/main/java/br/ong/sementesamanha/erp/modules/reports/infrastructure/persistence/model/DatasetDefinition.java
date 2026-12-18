package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model;

import br.ong.sementesamanha.erp.modules.education.infraestructure.enums.LookupTypeEnum;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.DatasetMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.FilterOptionDTO;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public record DatasetDefinition(
        DatasetKey datasetKey,
        String label,
        String description,
        String fromClause,
        String defaultSortColumn,
        List<String> defaultColumns,
        Map<String, ColumnDefinition> columns,
        Map<String, FilterDefinition> filters
) {
    public String key() {
        return datasetKey.key();
    }

    public DatasetMetadataDTO toMetadata() {
        return toMetadata(lookupType -> List.of());
    }

    public DatasetMetadataDTO toMetadata(Function<LookupTypeEnum, List<FilterOptionDTO>> lookupResolver) {
        return new DatasetMetadataDTO(
                datasetKey.key(),
                label,
                description,
                defaultColumns,
                columns.values().stream().map(ColumnDefinition::toMetadata).toList(),
                filters.values().stream()
                        .map(filter -> filter.toMetadata(
                                filter.lookupType() != null ? lookupResolver.apply(filter.lookupType()) : List.of()
                        ))
                        .toList()
        );
    }

    public static Map<String, ColumnDefinition> indexColumns(List<ColumnDefinition> definitions) {
        Map<String, ColumnDefinition> indexed = new LinkedHashMap<>();
        for (ColumnDefinition definition : definitions) {
            indexed.put(definition.key(), definition);
        }
        return Collections.unmodifiableMap(indexed);
    }

    public static Map<String, FilterDefinition> indexFilters(List<FilterDefinition> definitions) {
        Map<String, FilterDefinition> indexed = new LinkedHashMap<>();
        for (FilterDefinition definition : definitions) {
            indexed.put(definition.key(), definition);
        }
        return Collections.unmodifiableMap(indexed);
    }
}
