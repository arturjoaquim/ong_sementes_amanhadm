package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.FilterMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.FilterOptionDTO;

import java.util.List;

public record FilterDefinition(
        String key,
        String label,
        FilterType type,
        List<FilterOptionDTO> options,
        String sqlPredicate,
        ParamType paramType
) {
    public static final List<FilterOptionDTO> BOOLEAN_OPTIONS = List.of(
            new FilterOptionDTO("true", "Sim"),
            new FilterOptionDTO("false", "Não")
    );

    public static FilterDefinition booleanFilter(String key, String label, String sqlPredicate) {
        return new FilterDefinition(key, label, FilterType.BOOLEAN, BOOLEAN_OPTIONS, sqlPredicate, ParamType.BOOLEAN);
    }

    public static FilterDefinition stringLikeFilter(String key, String label, String sqlPredicate) {
        return new FilterDefinition(key, label, FilterType.STRING, List.of(), sqlPredicate, ParamType.STRING_LIKE);
    }

    public static FilterDefinition dateFilter(String key, String label, String sqlPredicate, ParamType paramType) {
        return new FilterDefinition(key, label, FilterType.DATE, List.of(), sqlPredicate, paramType);
    }

    public FilterMetadataDTO toMetadata() {
        return new FilterMetadataDTO(key, label, type.name(), options);
    }
}
