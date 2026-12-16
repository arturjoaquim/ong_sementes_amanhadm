package br.ong.sementesamanha.erp.modules.reports.application.dtos;

import java.util.List;
import java.util.Map;

public final class ReportDtos {

    private ReportDtos() {}

    public record ColumnMetadataDTO(
            String key,
            String label,
            String type,
            boolean sortable
    ) {}

    public record FilterOptionDTO(
            String value,
            String label
    ) {}

    public record FilterMetadataDTO(
            String key,
            String label,
            String type,
            List<FilterOptionDTO> options
    ) {}

    public record DatasetMetadataDTO(
            String key,
            String label,
            String description,
            List<String> defaultColumns,
            List<ColumnMetadataDTO> columns,
            List<FilterMetadataDTO> filters
    ) {}

    public record ReportMetadataDTO(
            List<DatasetMetadataDTO> datasets
    ) {}

    public record ReportQueryRequestDTO(
            String datasetKey,
            List<String> columns,
            Map<String, Object> filters,
            String sortField,
            String sortDirection,
            Integer page,
            Integer size
    ) {}

    public record ReportPreviewResponseDTO(
            String datasetKey,
            List<ColumnMetadataDTO> columns,
            List<Map<String, Object>> rows,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record SaveReportTemplateRequestDTO(
            String name,
            String description,
            String datasetKey,
            List<String> columns,
            Map<String, Object> filters,
            String sortField,
            String sortDirection,
            boolean shared
    ) {}

    public record SavedReportTemplateDTO(
            Long id,
            String name,
            String description,
            String datasetKey,
            List<String> columns,
            Map<String, Object> filters,
            String sortField,
            String sortDirection,
            boolean shared,
            boolean owner
    ) {}
}
