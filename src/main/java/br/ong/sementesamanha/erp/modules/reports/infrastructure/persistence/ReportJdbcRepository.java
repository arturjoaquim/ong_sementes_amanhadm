package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence;

import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.ColumnDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.FilterDefinition;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Repository
public class ReportJdbcRepository {

    private static final String SORT_ASC = "ASC";
    private static final String SORT_DESC = "DESC";

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public ReportJdbcRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long count(DatasetDefinition dataset, Map<String, Object> filters) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whereClause = buildWhereClause(dataset, filters, params);
        String countSql = "SELECT COUNT(*) " + dataset.fromClause() + whereClause;
        Long total = jdbcTemplate.queryForObject(countSql, params, Long.class);
        return total != null ? total : 0L;
    }

    public List<Map<String, Object>> queryPage(
            DatasetDefinition dataset,
            List<ColumnDefinition> selectedColumns,
            Map<String, Object> filters,
            String sortField,
            String sortDirection,
            int page,
            int size
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whereClause = buildWhereClause(dataset, filters, params);
        String orderByClause = buildOrderByClause(dataset, sortField, sortDirection);

        String selectSql = buildSelectSql(selectedColumns, dataset, whereClause, orderByClause)
                + " LIMIT :_limit OFFSET :_offset";
        params.addValue("_limit", size);
        params.addValue("_offset", (long) page * size);

        return jdbcTemplate.query(selectSql, params, (rs, rowNum) -> extractRow(rs, selectedColumns));
    }

    public void streamRows(
            DatasetDefinition dataset,
            List<ColumnDefinition> selectedColumns,
            Map<String, Object> filters,
            String sortField,
            String sortDirection,
            int maxRows,
            Consumer<Map<String, Object>> rowConsumer
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whereClause = buildWhereClause(dataset, filters, params);
        String orderByClause = buildOrderByClause(dataset, sortField, sortDirection);

        String selectSql = buildSelectSql(selectedColumns, dataset, whereClause, orderByClause)
                + " LIMIT :_limit";
        params.addValue("_limit", maxRows);

        jdbcTemplate.query(selectSql, params, rs -> {
            rowConsumer.accept(extractRow(rs, selectedColumns));
        });
    }

    private static Map<String, Object> extractRow(ResultSet rs, List<ColumnDefinition> selectedColumns)
            throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        for (ColumnDefinition column : selectedColumns) {
            row.put(column.key(), rs.getObject(column.key()));
        }
        return row;
    }

    private static String buildSelectSql(
            List<ColumnDefinition> columns,
            DatasetDefinition dataset,
            String whereClause,
            String orderByClause
    ) {
        StringBuilder select = new StringBuilder("SELECT ");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                select.append(", ");
            }
            ColumnDefinition col = columns.get(i);
            // Alias vem exclusivamente do catálogo estático (whitelist)
            select.append(col.sqlExpression()).append(" AS \"").append(col.key()).append("\"");
        }
        select.append(" ").append(dataset.fromClause()).append(whereClause).append(orderByClause);
        return select.toString();
    }

    private static String buildWhereClause(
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
            if (isEmptyFilterValue(rawValue)) {
                continue;
            }
            FilterDefinition filter = dataset.filters().get(entry.getKey());
            if (filter == null) {
                throw new IllegalArgumentException(
                        "Filtro não permitido para " + dataset.key() + ": " + entry.getKey()
                );
            }
            Object converted = convertFilterValue(filter, rawValue);
            if (converted instanceof Collection<?> list && list.isEmpty()) {
                continue;
            }
            predicates.add(filter.sqlPredicate());
            params.addValue(filter.key(), converted);
        }
        if (predicates.isEmpty()) {
            return "";
        }
        return " WHERE " + String.join(" AND ", predicates);
    }

    private static boolean isEmptyFilterValue(Object rawValue) {
        if (rawValue == null) {
            return true;
        }
        if (rawValue instanceof Collection<?> collection) {
            return collection.isEmpty();
        }
        return String.valueOf(rawValue).isBlank();
    }

    private static Object convertFilterValue(FilterDefinition filter, Object rawValue) {
        return switch (filter.paramType()) {
            case STRING_LIKE -> "%" + String.valueOf(rawValue).trim() + "%";
            case BOOLEAN -> Boolean.parseBoolean(String.valueOf(rawValue).trim());
            case DATE_FROM, DATE_TO -> parseLocalDate(filter.key(), String.valueOf(rawValue).trim());
            case LONG_EXACT -> parseLong(filter.key(), String.valueOf(rawValue).trim());
            case LONG_LIST -> parseLongList(filter.key(), rawValue);
            case INTEGER_GTE, INTEGER_LTE -> parseInteger(filter.key(), String.valueOf(rawValue).trim());
            case DECIMAL_GTE, DECIMAL_LTE -> parseBigDecimal(filter.key(), String.valueOf(rawValue).trim());
        };
    }

    private static LocalDate parseLocalDate(String key, String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data inválida para filtro " + key + ": " + value);
        }
    }

    private static Long parseLong(String key, String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor numérico inválido para filtro " + key);
        }
    }

    private static Integer parseInteger(String key, String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor inteiro inválido para filtro " + key);
        }
    }

    private static BigDecimal parseBigDecimal(String key, String value) {
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor decimal inválido para filtro " + key);
        }
    }

    private static List<Long> parseLongList(String key, Object rawValue) {
        if (rawValue instanceof Collection<?> collection) {
            return collection.stream()
                    .map(item -> parseLong(key, String.valueOf(item).trim()))
                    .toList();
        }
        return Arrays.stream(String.valueOf(rawValue).split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> parseLong(key, s))
                .toList();
    }

    private static String buildOrderByClause(DatasetDefinition dataset, String sortField, String sortDirection) {
        String resolvedField = (sortField != null && !sortField.isBlank())
                ? sortField
                : dataset.defaultSortColumn();

        ColumnDefinition column = dataset.columns().get(resolvedField);
        if (column == null || !column.sortable()) {
            throw new IllegalArgumentException("Campo de ordenação inválido: " + resolvedField);
        }
        String direction = SORT_DESC.equalsIgnoreCase(sortDirection) ? SORT_DESC : SORT_ASC;
        return " ORDER BY " + column.sqlExpression() + " " + direction;
    }
}
