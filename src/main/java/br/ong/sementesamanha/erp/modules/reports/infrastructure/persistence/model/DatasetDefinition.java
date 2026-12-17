package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.DatasetMetadataDTO;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        return new DatasetMetadataDTO(
                datasetKey.key(),
                label,
                description,
                defaultColumns,
                columns.values().stream().map(ColumnDefinition::toMetadata).toList(),
                filters.values().stream().map(FilterDefinition::toMetadata).toList()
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
