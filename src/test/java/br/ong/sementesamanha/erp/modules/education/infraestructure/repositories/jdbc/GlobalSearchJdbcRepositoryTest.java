package br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.jdbc;

import br.ong.sementesamanha.erp.modules.education.application.dtos.search.GlobalSearchItemDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.search.SearchCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GlobalSearchJdbcRepositoryTest {

    private GlobalSearchJdbcRepository repository;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:global_search_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                "sa",
                ""
        );
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        repository = new GlobalSearchJdbcRepository(jdbcTemplate);

        jdbcTemplate.execute("CREATE SCHEMA IF NOT EXISTS sistema");
        jdbcTemplate.execute("CREATE SCHEMA IF NOT EXISTS lookup");
        jdbcTemplate.execute("CREATE SCHEMA IF NOT EXISTS pessoas");
        jdbcTemplate.execute("CREATE SCHEMA IF NOT EXISTS rh");
        jdbcTemplate.execute("CREATE SCHEMA IF NOT EXISTS academico");

        jdbcTemplate.execute("DROP TABLE IF EXISTS academico.alunos_responsaveis");
        jdbcTemplate.execute("DROP TABLE IF EXISTS academico.responsaveis_legais");
        jdbcTemplate.execute("DROP TABLE IF EXISTS academico.alunos");
        jdbcTemplate.execute("DROP TABLE IF EXISTS academico.oficinas");
        jdbcTemplate.execute("DROP TABLE IF EXISTS rh.funcionarios");
        jdbcTemplate.execute("DROP TABLE IF EXISTS sistema.usuarios_grupos");
        jdbcTemplate.execute("DROP TABLE IF EXISTS sistema.grupos_acesso");
        jdbcTemplate.execute("DROP TABLE IF EXISTS sistema.usuarios");
        jdbcTemplate.execute("DROP TABLE IF EXISTS lookup.cargos");
        jdbcTemplate.execute("DROP TABLE IF EXISTS pessoas.contatos");
        jdbcTemplate.execute("DROP TABLE IF EXISTS pessoas.fisicas");
        jdbcTemplate.execute("DROP TABLE IF EXISTS pessoas.cadastro");

        jdbcTemplate.execute("CREATE TABLE pessoas.cadastro (id BIGINT PRIMARY KEY)");
        jdbcTemplate.execute("CREATE TABLE pessoas.fisicas (pessoa_id BIGINT PRIMARY KEY, nome VARCHAR(255) NOT NULL)");
        jdbcTemplate.execute("CREATE TABLE pessoas.contatos (id BIGINT PRIMARY KEY, pessoa_id BIGINT, email VARCHAR(150))");
        jdbcTemplate.execute("CREATE TABLE lookup.cargos (id BIGINT PRIMARY KEY, nome VARCHAR(100))");
        jdbcTemplate.execute("CREATE TABLE sistema.usuarios (id BIGINT PRIMARY KEY, login VARCHAR(50), ativo BOOLEAN)");
        jdbcTemplate.execute("CREATE TABLE sistema.grupos_acesso (id BIGINT PRIMARY KEY, nome VARCHAR(50))");
        jdbcTemplate.execute("CREATE TABLE sistema.usuarios_grupos (usuario_id BIGINT, grupo_id BIGINT)");
        jdbcTemplate.execute("CREATE TABLE rh.funcionarios (id BIGINT PRIMARY KEY, pessoa_id BIGINT, cargo_id BIGINT, usuario_sistema_id BIGINT)");
        jdbcTemplate.execute("CREATE TABLE academico.oficinas (id BIGINT PRIMARY KEY, nome_oficina VARCHAR(200), maximo_participantes INT, ativo BOOLEAN)");
        jdbcTemplate.execute("CREATE TABLE academico.alunos (id BIGINT PRIMARY KEY, pessoa_id BIGINT, responsavel_transporte VARCHAR(255), ativo BOOLEAN)");
        jdbcTemplate.execute("CREATE TABLE academico.responsaveis_legais (id BIGINT PRIMARY KEY, pessoa_id BIGINT)");
        jdbcTemplate.execute("CREATE TABLE academico.alunos_responsaveis (aluno_id BIGINT, responsavel_id BIGINT)");

        jdbcTemplate.execute("INSERT INTO pessoas.cadastro VALUES (1), (2), (3)");
        jdbcTemplate.execute("INSERT INTO pessoas.fisicas VALUES (1, 'Maria Eduarda'), (2, 'Rosangela Lopez'), (3, 'Artur Silva')");
        jdbcTemplate.execute("INSERT INTO pessoas.contatos VALUES (1, 3, 'artur@sementes.org')");
        jdbcTemplate.execute("INSERT INTO lookup.cargos VALUES (1, 'Professor')");
        jdbcTemplate.execute("INSERT INTO sistema.usuarios VALUES (10, 'artur-prof', TRUE)");
        jdbcTemplate.execute("INSERT INTO sistema.grupos_acesso VALUES (1, 'PROFESSOR')");
        jdbcTemplate.execute("INSERT INTO sistema.usuarios_grupos VALUES (10, 1)");
        jdbcTemplate.execute("INSERT INTO rh.funcionarios VALUES (20, 3, 1, 10)");
        jdbcTemplate.execute("INSERT INTO academico.oficinas VALUES (30, 'Informática Básica', 20, TRUE)");
        jdbcTemplate.execute("INSERT INTO academico.alunos VALUES (40, 1, NULL, TRUE)");
        jdbcTemplate.execute("INSERT INTO academico.responsaveis_legais VALUES (50, 2)");
        jdbcTemplate.execute("INSERT INTO academico.alunos_responsaveis VALUES (40, 50)");
    }

    @Test
    void searchesStudentsByNameOrGuardianWithLimit() {
        List<GlobalSearchItemDTO> byStudent = repository.searchStudents("maria", 5);
        List<GlobalSearchItemDTO> byGuardian = repository.searchStudents("rosangela", 5);

        assertEquals(1, byStudent.size());
        assertEquals(SearchCategory.STUDENTS, byStudent.getFirst().category());
        assertEquals("Maria Eduarda", byStudent.getFirst().title());
        assertEquals("Rosangela Lopez", byStudent.getFirst().subtitle());

        assertEquals(1, byGuardian.size());
        assertEquals(40L, byGuardian.getFirst().id());
    }

    @Test
    void searchesWorkshopsEmployeesAndUsers() {
        List<GlobalSearchItemDTO> workshops = repository.searchWorkshops("informática", 5);
        List<GlobalSearchItemDTO> employees = repository.searchEmployees("artur@sementes", 5);
        List<GlobalSearchItemDTO> users = repository.searchUsers("professor", 5);

        assertEquals(1, workshops.size());
        assertEquals("Informática Básica", workshops.getFirst().title());

        assertEquals(1, employees.size());
        assertEquals("Artur Silva", employees.getFirst().title());

        assertEquals(1, users.size());
        assertEquals("artur-prof", users.getFirst().title());
    }

    @Test
    void escapesWildcardsSoPercentDoesNotMatchEverything() {
        assertTrue(repository.searchWorkshops("%", 5).isEmpty());
        assertTrue(repository.searchStudents("_", 5).isEmpty());
    }
}
