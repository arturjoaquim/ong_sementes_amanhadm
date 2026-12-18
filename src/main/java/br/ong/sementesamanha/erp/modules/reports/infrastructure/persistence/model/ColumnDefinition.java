package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ColumnMetadataDTO;

public record ColumnDefinition(
        String key,
        String label,
        ColumnType type,
        boolean sortable,
        String sqlExpression
) {
    public ColumnMetadataDTO toMetadata() {
        return new ColumnMetadataDTO(key, label, type.name(), sortable);
    }
}
