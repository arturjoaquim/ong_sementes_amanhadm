package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence;

import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.StudentsDatasetProvider;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportJdbcRepositoryTest {

    @Mock
    private NamedParameterJdbcTemplate jdbcTemplate;

    private ReportJdbcRepository repository;
    private DatasetDefinition studentsDataset;

    @BeforeEach
    void setUp() {
        repository = new ReportJdbcRepository(jdbcTemplate);
        studentsDataset = new StudentsDatasetProvider().getDataset();
    }

    @Test
    void shouldRejectDisallowedFilterAndNonSortableColumn() {
        var columns = List.of(studentsDataset.columns().get("nome"));

        assertThrows(IllegalArgumentException.class, () ->
                repository.count(studentsDataset, Map.of("sqlInjection", "1=1")));

        assertThrows(IllegalArgumentException.class, () ->
                repository.queryPage(studentsDataset, columns, Map.of(), "celular", "ASC", 0, 25));

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    @SuppressWarnings("unchecked")
    void queryPageShouldBuildParameterizedSelectWithOrderAndPagination() {
        var columns = List.of(
                studentsDataset.columns().get("id"),
                studentsDataset.columns().get("nome")
        );
        when(jdbcTemplate.query(anyString(), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenReturn(List.of(Map.of("id", 1L, "nome", "Maria")));

        var rows = repository.queryPage(
                studentsDataset,
                columns,
                Map.of("nome", "Maria", "ativo", true, "niveisEnsinoIds", List.of("1", "2"), "idadeMin", "10"),
                "nome",
                "DESC",
                0,
                25
        );

        assertEquals(1, rows.size());
        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).query(sqlCaptor.capture(), any(MapSqlParameterSource.class), any(RowMapper.class));
        assertTrue(sqlCaptor.getValue().contains("WHERE "));
        assertTrue(sqlCaptor.getValue().contains("LOWER(pf.nome) LIKE LOWER(:nome)"));
        assertTrue(sqlCaptor.getValue().contains("a.ativo = :ativo"));
        assertTrue(sqlCaptor.getValue().contains("esc.nivel_ensino_id IN (:niveisEnsinoIds)"));
        assertTrue(sqlCaptor.getValue().contains("AGE(CURRENT_DATE, pf.data_nascimento)) >= :idadeMin"));
        assertTrue(sqlCaptor.getValue().contains("ORDER BY pf.nome DESC"));
        assertTrue(sqlCaptor.getValue().contains("LIMIT :_limit OFFSET :_offset"));
    }
}
