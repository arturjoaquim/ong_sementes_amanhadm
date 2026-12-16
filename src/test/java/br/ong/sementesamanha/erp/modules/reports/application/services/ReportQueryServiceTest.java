package br.ong.sementesamanha.erp.modules.reports.application.services;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportPreviewResponseDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportQueryRequestDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.io.StringWriter;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportQueryServiceTest {

    @Mock
    private NamedParameterJdbcTemplate jdbcTemplate;

    private ReportCatalog catalog;
    private ReportQueryService service;

    @BeforeEach
    void setUp() {
        catalog = new ReportCatalog();
        service = new ReportQueryService(catalog, jdbcTemplate);
    }

    @Test
    void catalogShouldExposeAllExpectedDatasets() {
        var keys = catalog.getMetadata().datasets().stream()
                .map(d -> d.key())
                .toList();
        assertEquals(List.of("STUDENTS", "WORKSHOPS", "ATTENDANCE", "EMPLOYEES", "FAMILIES"), keys);
    }

    @Test
    void previewShouldRejectUnknownDatasetColumnFilterAndSort() {
        assertThrows(IllegalArgumentException.class, () ->
                service.preview(new ReportQueryRequestDTO("INVALID", List.of("id"), Map.of(), null, null, 0, 10)));

        assertThrows(IllegalArgumentException.class, () ->
                service.preview(new ReportQueryRequestDTO("STUDENTS", List.of("senha_hash"), Map.of(), null, null, 0, 10)));

        assertThrows(IllegalArgumentException.class, () ->
                service.preview(new ReportQueryRequestDTO("STUDENTS", List.of("nome"), Map.of("sqlInjection", "1=1"), null, null, 0, 10)));

        assertThrows(IllegalArgumentException.class, () ->
                service.preview(new ReportQueryRequestDTO("STUDENTS", List.of("nome"), Map.of(), "celular", "ASC", 0, 10)));

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    @SuppressWarnings("unchecked")
    void previewShouldExecuteParameterizedQueryAndReturnPaginatedResult() {
        when(jdbcTemplate.queryForObject(anyString(), any(MapSqlParameterSource.class), eq(Long.class)))
                .thenReturn(1L);
        when(jdbcTemplate.query(anyString(), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenReturn(List.of(Map.of("id", 10L, "nome", "Maria Silva")));

        ReportPreviewResponseDTO result = service.preview(new ReportQueryRequestDTO(
                "STUDENTS",
                List.of("id", "nome"),
                Map.of("nome", "Maria", "ativo", true),
                "nome",
                "DESC",
                0,
                25
        ));

        assertEquals("STUDENTS", result.datasetKey());
        assertEquals(1L, result.totalElements());
        assertEquals(1, result.totalPages());
        assertEquals(1, result.rows().size());
        assertEquals("Maria Silva", result.rows().get(0).get("nome"));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).query(sqlCaptor.capture(), any(MapSqlParameterSource.class), any(RowMapper.class));
        assertTrue(sqlCaptor.getValue().contains("ORDER BY pf.nome DESC"));
        assertTrue(sqlCaptor.getValue().contains("LIMIT :_limit OFFSET :_offset"));
    }

    @Test
    void escapeCsvCellShouldNeutralizeFormulaInjectionAndQuoteSpecialChars() {
        assertEquals("'=CMD()", ReportQueryService.escapeCsvCell("=CMD()"));
        assertEquals("'+1+1", ReportQueryService.escapeCsvCell("+1+1"));
        assertEquals("'-1+1", ReportQueryService.escapeCsvCell("-1+1"));
        assertEquals("'@SUM(A1)", ReportQueryService.escapeCsvCell("@SUM(A1)"));
        assertEquals("\"João; Maria\"", ReportQueryService.escapeCsvCell("João; Maria"));
        assertEquals("\"Com \"\"aspas\"\"\"", ReportQueryService.escapeCsvCell("Com \"aspas\""));
    }

    @Test
    void exportCsvShouldWriteBomHeaderAndRows() throws Exception {
        doAnswer(invocation -> {
            RowCallbackHandler handler = invocation.getArgument(2);
            ResultSet rs = mock(ResultSet.class);
            when(rs.getObject("nome")).thenReturn("Ana");
            when(rs.getObject("ativo")).thenReturn(true);
            handler.processRow(rs);
            return null;
        }).when(jdbcTemplate).query(anyString(), any(MapSqlParameterSource.class), any(RowCallbackHandler.class));

        StringWriter writer = new StringWriter();
        service.exportCsv(
                new ReportQueryRequestDTO("WORKSHOPS", List.of("nome", "ativo"), Map.of(), null, null, null, null),
                writer,
                42L
        );

        String csv = writer.toString();
        assertTrue(csv.startsWith("\uFEFFNome da Oficina;Ativa\r\n"));
        assertTrue(csv.contains("Ana;Sim\r\n"));
    }
}
