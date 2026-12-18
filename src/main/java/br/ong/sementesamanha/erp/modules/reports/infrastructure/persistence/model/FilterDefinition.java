package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model;

import br.ong.sementesamanha.erp.modules.education.infraestructure.enums.LookupTypeEnum;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.FilterMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.FilterOptionDTO;

import java.util.List;

public record FilterDefinition(
        String key,
        String label,
        FilterType type,
        List<FilterOptionDTO> options,
        LookupTypeEnum lookupType,
        String sqlPredicate,
        ParamType paramType
) {
    public static final List<FilterOptionDTO> BOOLEAN_OPTIONS = List.of(
            new FilterOptionDTO("true", "Sim"),
            new FilterOptionDTO("false", "Não")
    );

    public static FilterDefinition booleanFilter(String key, String label, String sqlPredicate) {
        return new FilterDefinition(key, label, FilterType.BOOLEAN, BOOLEAN_OPTIONS, null, sqlPredicate, ParamType.BOOLEAN);
    }

    public static FilterDefinition stringLikeFilter(String key, String label, String sqlPredicate) {
        return new FilterDefinition(key, label, FilterType.STRING, List.of(), null, sqlPredicate, ParamType.STRING_LIKE);
    }

    public static FilterDefinition numberFilter(String key, String label, String sqlPredicate, ParamType paramType) {
        return new FilterDefinition(key, label, FilterType.NUMBER, List.of(), null, sqlPredicate, paramType);
    }

    public static FilterDefinition dateFilter(String key, String label, String sqlPredicate, ParamType paramType) {
        return new FilterDefinition(key, label, FilterType.DATE, List.of(), null, sqlPredicate, paramType);
    }

    public static FilterDefinition selectFilter(String key, String label, LookupTypeEnum lookupType, String sqlPredicate) {
        return new FilterDefinition(key, label, FilterType.SELECT, List.of(), lookupType, sqlPredicate, ParamType.LONG_EXACT);
    }

    public static FilterDefinition multiSelectFilter(String key, String label, LookupTypeEnum lookupType, String sqlPredicate) {
        return new FilterDefinition(key, label, FilterType.MULTI_SELECT, List.of(), lookupType, sqlPredicate, ParamType.LONG_LIST);
    }

    public FilterMetadataDTO toMetadata(List<FilterOptionDTO> resolvedOptions) {
        List<FilterOptionDTO> finalOptions = (resolvedOptions != null && !resolvedOptions.isEmpty())
                ? resolvedOptions
                : options;
        return new FilterMetadataDTO(key, label, type.name(), finalOptions);
    }
}
