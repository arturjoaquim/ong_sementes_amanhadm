package br.ong.sementesamanha.erp.modules.reports.application.services;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportPreviewResponseDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportQueryRequestDTO;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.ReportCatalog;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.ReportJdbcRepository;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.AttendanceDatasetProvider;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.EmployeesDatasetProvider;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.FamiliesDatasetProvider;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.StudentsDatasetProvider;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.WorkshopsDatasetProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.StringWriter;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportQueryServiceTest {

    @Mock
    private ReportJdbcRepository reportJdbcRepository;

    private ReportCatalog catalog;
    private ReportQueryService service;

    @BeforeEach
    void setUp() {
        catalog = new ReportCatalog(List.of(
                new FamiliesDatasetProvider(),
                new StudentsDatasetProvider(),
                new AttendanceDatasetProvider(),
                new WorkshopsDatasetProvider(),
                new EmployeesDatasetProvider()
        ));
        service = new ReportQueryService(catalog, reportJdbcRepository);
    }

    @Test
    void catalogShouldExposeAllExpectedDatasetsInDeterministicOrder() {
        var keys = catalog.getMetadata().datasets().stream()
                .map(d -> d.key())
                .toList();
        assertEquals(List.of("STUDENTS", "WORKSHOPS", "ATTENDANCE", "EMPLOYEES", "FAMILIES"), keys);
    }

    @Test
    void previewShouldRejectUnknownDatasetAndColumnBeforeCallingRepository() {
        assertThrows(IllegalArgumentException.class, () ->
                service.preview(new ReportQueryRequestDTO("INVALID", List.of("id"), Map.of(), null, null, 0, 10)));

        assertThrows(IllegalArgumentException.class, () ->
                service.preview(new ReportQueryRequestDTO("STUDENTS", List.of("senha_hash"), Map.of(), null, null, 0, 10)));

        verifyNoInteractions(reportJdbcRepository);
    }

    @Test
    void previewShouldDelegateToRepositoryAndReturnPaginatedResult() {
        when(reportJdbcRepository.count(any(), anyMap())).thenReturn(1L);
        when(reportJdbcRepository.queryPage(any(), anyList(), anyMap(), eq("nome"), eq("DESC"), eq(0), eq(25)))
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
    @SuppressWarnings("unchecked")
    void exportCsvShouldWriteBomHeaderAndRows() throws Exception {
        doAnswer(invocation -> {
            Consumer<Map<String, Object>> consumer = invocation.getArgument(6);
            consumer.accept(Map.of("nome", "Ana", "ativo", true));
            return null;
        }).when(reportJdbcRepository).streamRows(any(), anyList(), any(), any(), any(), anyInt(), any());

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
