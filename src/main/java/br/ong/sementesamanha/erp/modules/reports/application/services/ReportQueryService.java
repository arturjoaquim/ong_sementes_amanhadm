package br.ong.sementesamanha.erp.modules.reports.application.services;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ColumnMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportPreviewResponseDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportQueryRequestDTO;
import br.ong.sementesamanha.erp.modules.reports.application.services.ReportCatalog.ColumnDefinition;
import br.ong.sementesamanha.erp.modules.reports.application.services.ReportCatalog.DatasetDefinition;
import br.ong.sementesamanha.erp.modules.reports.application.services.ReportCatalog.FilterDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.Writer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReportQueryService {

    private static final Logger log = LoggerFactory.getLogger(ReportQueryService.class);
    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_EXPORT_ROWS = 10_000;

    private final ReportCatalog catalog;
    private final NamedParameterJdbcTemplate jdbcTemplate;

    public ReportQueryService(ReportCatalog catalog, NamedParameterJdbcTemplate jdbcTemplate) {
        this.catalog = catalog;
        this.jdbcTemplate = jdbcTemplate;
    }

    public ReportPreviewResponseDTO preview(ReportQueryRequestDTO request) {
        DatasetDefinition dataset = catalog.getDataset(request.datasetKey());
        List<ColumnDefinition> selectedColumns = resolveColumns(dataset, request.columns());

        MapSqlParameterSource params = new MapSqlParameterSource();
        String whereClause = buildWhereClause(dataset, request.filters(), params);
        String orderByClause = buildOrderByClause(dataset, request.sortField(), request.sortDirection());

        int page = request.page() != null && request.page() >= 0 ? request.page() : 0;
        int size = request.size() != null && request.size() > 0
                ? Math.min(request.size(), MAX_PAGE_SIZE)
                : DEFAULT_PAGE_SIZE;

        String countSql = "SELECT COUNT(*) " + dataset.fromClause() + whereClause;
        Long total = jdbcTemplate.queryForObject(countSql, params, Long.class);
        long totalElements = total != null ? total : 0L;

        String selectSql = buildSelectSql(selectedColumns, dataset, whereClause, orderByClause)
                + " LIMIT :_limit OFFSET :_offset";
        params.addValue("_limit", size);
        params.addValue("_offset", (long) page * size);

        List<Map<String, Object>> rows = jdbcTemplate.query(selectSql, params, (rs, rowNum) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            for (ColumnDefinition col : selectedColumns) {
                row.put(col.key(), rs.getObject(col.key()));
            }
            return row;
        });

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
        List<ColumnDefinition> selectedColumns = resolveColumns(dataset, request.columns());

        MapSqlParameterSource params = new MapSqlParameterSource();
        String whereClause = buildWhereClause(dataset, request.filters(), params);
        String orderByClause = buildOrderByClause(dataset, request.sortField(), request.sortDirection());

        String selectSql = buildSelectSql(selectedColumns, dataset, whereClause, orderByClause)
                + " LIMIT :_limit";
        params.addValue("_limit", MAX_EXPORT_ROWS);

        log.info("Exportacao de relatorio iniciada: dataset={}, colunas={}, usuarioId={}",
                dataset.key(), selectedColumns.size(), userId);

        // UTF-8 BOM para abertura correta de acentos no Microsoft Excel (pt-BR)
        writer.write('\uFEFF');

        for (int i = 0; i < selectedColumns.size(); i++) {
            if (i > 0) writer.write(';');
            writer.write(escapeCsvCell(selectedColumns.get(i).label()));
        }
        writer.write("\r\n");

        jdbcTemplate.query(selectSql, params, rs -> {
            try {
                for (int i = 0; i < selectedColumns.size(); i++) {
                    if (i > 0) writer.write(';');
                    Object val = rs.getObject(selectedColumns.get(i).key());
                    writer.write(escapeCsvCell(formatValue(val)));
                }
                writer.write("\r\n");
            } catch (IOException e) {
                throw new RuntimeException("Erro ao escrever stream CSV", e);
            }
        });

        writer.flush();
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
        if (val == null) return "";
        if (val instanceof Boolean b) return b ? "Sim" : "Não";
        return String.valueOf(val);
    }

    private List<ColumnDefinition> resolveColumns(DatasetDefinition dataset, List<String> requestedColumns) {
        List<String> keys = (requestedColumns == null || requestedColumns.isEmpty())
                ? dataset.defaultColumns()
                : requestedColumns;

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

    private String buildSelectSql(
            List<ColumnDefinition> columns,
            DatasetDefinition dataset,
            String whereClause,
            String orderByClause
    ) {
        StringBuilder select = new StringBuilder("SELECT ");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) select.append(", ");
            ColumnDefinition col = columns.get(i);
            // Alias vem exclusivamente do catálogo estático (whitelist)
            select.append(col.sqlExpression()).append(" AS \"").append(col.key()).append("\"");
        }
        select.append(" ").append(dataset.fromClause()).append(whereClause).append(orderByClause);
        return select.toString();
    }

    private String buildWhereClause(
            DatasetDefinition dataset,
            Map<String, Object> filters,
            MapSqlParameterSource params
    ) {
        if (filters == null || filters.isEmpty()) {
            return "";
        }
        List<String> predicates = new ArrayList<>();
        for (Map.Entry<String, Object> entry : filters.entrySet()) {
            Object rawValue = entry.getValue();
            if (rawValue == null || String.valueOf(rawValue).isBlank()) {
                continue;
            }
            FilterDefinition filter = dataset.filters().get(entry.getKey());
            if (filter == null) {
                throw new IllegalArgumentException("Filtro não permitido para " + dataset.key() + ": " + entry.getKey());
            }
            Object typedValue = convertFilterValue(filter, rawValue);
            predicates.add(filter.sqlPredicate());
            params.addValue(filter.key(), typedValue);
        }
        if (predicates.isEmpty()) {
            return "";
        }
        return " WHERE " + String.join(" AND ", predicates);
    }

    private Object convertFilterValue(FilterDefinition filter, Object rawValue) {
        String str = String.valueOf(rawValue).trim();
        return switch (filter.paramType()) {
            case STRING_LIKE -> "%" + str + "%";
            case BOOLEAN -> Boolean.parseBoolean(str);
            case DATE_FROM, DATE_TO -> {
                try {
                    yield LocalDate.parse(str);
                } catch (DateTimeParseException e) {
                    throw new IllegalArgumentException("Data inválida para filtro " + filter.key() + ": " + str);
                }
            }
            case LONG_EXACT -> {
                try {
                    yield Long.parseLong(str);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Valor numérico inválido para filtro " + filter.key());
                }
            }
        };
    }

    private String buildOrderByClause(DatasetDefinition dataset, String sortField, String sortDirection) {
        String resolvedField = (sortField != null && !sortField.isBlank())
                ? sortField
                : dataset.defaultSortColumn();

        ColumnDefinition col = dataset.columns().get(resolvedField);
        if (col == null || !col.sortable()) {
            throw new IllegalArgumentException("Campo de ordenação inválido: " + resolvedField);
        }
        String dir = "DESC".equalsIgnoreCase(sortDirection) ? "DESC" : "ASC";
        return " ORDER BY " + col.sqlExpression() + " " + dir;
    }
}
