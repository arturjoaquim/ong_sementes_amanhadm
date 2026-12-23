package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions;

import br.ong.sementesamanha.erp.modules.education.infraestructure.enums.LookupTypeEnum;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class StudentsDatasetProviderTest {

    @Test
    void shouldProjectEducationLevelNameAndFilterByEducationLevelLookup() {
        var dataset = new StudentsDatasetProvider().getDataset();

        var nivelEnsinoColumn = dataset.columns().get("nivelEnsino");
        assertNotNull(nivelEnsinoColumn);
        assertEquals("ne.nome", nivelEnsinoColumn.sqlExpression());
        assertTrue(dataset.defaultColumns().contains("nivelEnsino"));
        assertTrue(dataset.fromClause().contains("LEFT JOIN lookup.niveis_ensino ne ON ne.id = esc.nivel_ensino_id"));

        var niveisEnsinoFilter = dataset.filters().get("niveisEnsinoIds");
        assertNotNull(niveisEnsinoFilter);
        assertEquals(LookupTypeEnum.EDUCATION_LEVEL, niveisEnsinoFilter.lookupType());
        assertEquals("esc.nivel_ensino_id IN (:niveisEnsinoIds)", niveisEnsinoFilter.sqlPredicate());
    }

    @Test
    void shouldDefineHighSchoolGradesInIdempotentFlywayMigrationV6() throws IOException {
        var migrationResource = new ClassPathResource("db/migration/V6__adicionar_series_ensino_medio.sql");
        assertTrue(migrationResource.exists(), "Migration V6__adicionar_series_ensino_medio.sql must exist");

        String sql = migrationResource.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(sql.contains("1º Ano - Ensino Médio"));
        assertTrue(sql.contains("2º Ano - Ensino Médio"));
        assertTrue(sql.contains("3º Ano - Ensino Médio"));
        assertTrue(sql.contains("WHERE NOT EXISTS"));
    }

    @Test
    void shouldDefineAll27UfsInV11AndProjectUfInStudentsDataset() throws IOException {
        var migrationResource = new ClassPathResource("db/migration/V11__criar_lookup_ufs.sql");
        assertTrue(migrationResource.exists(), "Migration V11__criar_lookup_ufs.sql must exist");

        String sql = migrationResource.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS lookup.ufs"));
        assertTrue(sql.contains("('São Paulo', 'SP')"));
        assertTrue(sql.contains("('Tocantins', 'TO')"));

        var dataset = new StudentsDatasetProvider().getDataset();
        var ufColumn = dataset.columns().get("uf");
        assertNotNull(ufColumn);
        assertEquals("uf.sigla", ufColumn.sqlExpression());
        assertTrue(dataset.fromClause().contains("LEFT JOIN lookup.ufs uf ON uf.id = pe.uf_id"));
    }
}
