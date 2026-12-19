package br.ong.sementesamanha.erp.modules.reports.application.services;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ColumnMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportPreviewResponseDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportQueryRequestDTO;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.ReportCatalog;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.ReportJdbcRepository;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class ReportQueryService {

    private static final Logger log = LoggerFactory.getLogger(ReportQueryService.class);
    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_EXPORT_ROWS = 10_000;
    private static final char CSV_SEPARATOR = ';';
    private static final String CSV_LINE_END = "\r\n";

    private final ReportCatalog catalog;
    private final ReportJdbcRepository reportJdbcRepository;

    public ReportQueryService(ReportCatalog catalog, ReportJdbcRepository reportJdbcRepository) {
        this.catalog = catalog;
        this.reportJdbcRepository = reportJdbcRepository;
    }

    public ReportPreviewResponseDTO preview(ReportQueryRequestDTO request) {
        DatasetDefinition dataset = catalog.getDataset(request.datasetKey());
        ReportPermissionPolicy.assertCanAccessDataset(dataset.datasetKey());
        ReportPermissionPolicy.assertFiltersAllowed(dataset.datasetKey(), request.filters());
        List<ColumnDefinition> selectedColumns = resolveColumns(dataset, request.columns());

        int page = request.page() != null && request.page() >= 0 ? request.page() : 0;
        int size = request.size() != null && request.size() > 0
                ? Math.min(request.size(), MAX_PAGE_SIZE)
                : DEFAULT_PAGE_SIZE;

        long totalElements = reportJdbcRepository.count(dataset, request.filters());
        List<Map<String, Object>> rows = reportJdbcRepository.queryPage(
                dataset,
                selectedColumns,
                request.filters(),
                request.sortField(),
                request.sortDirection(),
                page,
                size
        );

        List<ColumnMetadataDTO> columnMetadata = selectedColumns.stream()
                .map(ColumnDefinition::toMetadata)
                .toList();
        int totalPages = size > 0 ? (int) Math.ceil((double) totalElements / size) : 0;

        return new ReportPreviewResponseDTO(
                dataset.key(),
                columnMetadata,
                rows,
                page,
                size,
                totalElements,
                totalPages
        );
    }

    public void exportCsv(ReportQueryRequestDTO request, Writer writer, Long userId) throws IOException {
        DatasetDefinition dataset = catalog.getDataset(request.datasetKey());
        ReportPermissionPolicy.assertCanAccessDataset(dataset.datasetKey());
        ReportPermissionPolicy.assertFiltersAllowed(dataset.datasetKey(), request.filters());
        List<ColumnDefinition> selectedColumns = resolveColumns(dataset, request.columns());

        log.info("Exportacao de relatorio iniciada: dataset={}, colunas={}, usuarioId={}",
                dataset.key(), selectedColumns.size(), userId);

        // UTF-8 BOM para abertura correta de acentos no Microsoft Excel (pt-BR)
        writer.write('\uFEFF');
        writeCsvHeader(writer, selectedColumns);

        reportJdbcRepository.streamRows(
                dataset,
                selectedColumns,
                request.filters(),
                request.sortField(),
                request.sortDirection(),
                MAX_EXPORT_ROWS,
                row -> writeCsvRow(writer, selectedColumns, row)
        );

        writer.flush();
    }

    private static void writeCsvHeader(Writer writer, List<ColumnDefinition> columns) throws IOException {
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                writer.write(CSV_SEPARATOR);
            }
            writer.write(escapeCsvCell(columns.get(i).label()));
        }
        writer.write(CSV_LINE_END);
    }

    private static void writeCsvRow(Writer writer, List<ColumnDefinition> columns, Map<String, Object> row) {
        try {
            for (int i = 0; i < columns.size(); i++) {
                if (i > 0) {
                    writer.write(CSV_SEPARATOR);
                }
                Object value = row.get(columns.get(i).key());
                writer.write(escapeCsvCell(formatValue(value)));
            }
            writer.write(CSV_LINE_END);
        } catch (IOException e) {
            throw new RuntimeException("Erro ao escrever stream CSV", e);
        }
    }

    /**
     * Escapa aspas e neutraliza CSV Formula Injection (CWE-1236) em valores vindos do banco.
     */
    static String escapeCsvCell(String raw) {
        if (raw == null) {
            return "";
        }
        String safe = raw;
        if (!safe.isEmpty()) {
            char first = safe.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                safe = "'" + safe;
            }
        }
        boolean needsQuotes = safe.contains(";") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r");
        if (needsQuotes) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    private static String formatValue(Object val) {
        if (val == null) {
            return "";
        }
        if (val instanceof Boolean b) {
            return b ? "Sim" : "Não";
        }
        return String.valueOf(val);
    }

    private List<ColumnDefinition> resolveColumns(DatasetDefinition dataset, List<String> requestedColumns) {
        boolean hasExplicitColumns = requestedColumns != null && !requestedColumns.isEmpty();
        List<String> keys = hasExplicitColumns
                ? requestedColumns
                : dataset.defaultColumns().stream()
                        .filter(col -> ReportPermissionPolicy.isColumnAllowed(dataset.datasetKey(), col))
                        .toList();

        if (hasExplicitColumns) {
            ReportPermissionPolicy.assertColumnsAllowed(dataset.datasetKey(), keys);
        }

        List<ColumnDefinition> resolved = new ArrayList<>();
        for (String key : keys) {
            ColumnDefinition def = dataset.columns().get(key);
            if (def == null) {
                throw new IllegalArgumentException("Coluna não permitida para " + dataset.key() + ": " + key);
            }
            resolved.add(def);
        }
        return resolved;
    }
}
