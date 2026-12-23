package br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.jdbc;

import br.ong.sementesamanha.erp.modules.education.application.dtos.search.GlobalSearchItemDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.search.SearchCategory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositorio JDBC leve para pesquisa global de entidades com projecao enxuta e LIMIT estrito.
 */
@Repository
public class GlobalSearchJdbcRepository {

    private static final String SQL_SEARCH_STUDENTS = """
            SELECT a.id,
                   pf.nome AS title,
                   COALESCE(
                       NULLIF(TRIM(a.responsavel_transporte), ''),
                       (SELECT rpf.nome
                          FROM academico.alunos_responsaveis ar
                          JOIN academico.responsaveis_legais rl ON rl.id = ar.responsavel_id
                          JOIN pessoas.fisicas rpf ON rpf.pessoa_id = rl.pessoa_id
                         WHERE ar.aluno_id = a.id
                         ORDER BY rl.id
                         LIMIT 1),
                       ''
                   ) AS subtitle,
                   COALESCE(a.ativo, TRUE) AS active
              FROM academico.alunos a
              JOIN pessoas.fisicas pf ON pf.pessoa_id = a.pessoa_id
             WHERE LOWER(pf.nome) LIKE LOWER(?) ESCAPE '\\'
                OR LOWER(COALESCE(a.responsavel_transporte, '')) LIKE LOWER(?) ESCAPE '\\'
                OR EXISTS (
                    SELECT 1
                      FROM academico.alunos_responsaveis ar
                      JOIN academico.responsaveis_legais rl ON rl.id = ar.responsavel_id
                      JOIN pessoas.fisicas rpf ON rpf.pessoa_id = rl.pessoa_id
                     WHERE ar.aluno_id = a.id
                       AND LOWER(rpf.nome) LIKE LOWER(?) ESCAPE '\\'
                )
             ORDER BY pf.nome ASC
             LIMIT ?
            """;

    private static final String SQL_SEARCH_WORKSHOPS = """
            SELECT o.id,
                   o.nome_oficina AS title,
                   CAST(o.maximo_participantes AS VARCHAR) || ' vagas' AS subtitle,
                   COALESCE(o.ativo, TRUE) AS active
              FROM academico.oficinas o
             WHERE LOWER(o.nome_oficina) LIKE LOWER(?) ESCAPE '\\'
             ORDER BY o.nome_oficina ASC
             LIMIT ?
            """;

    private static final String SQL_SEARCH_EMPLOYEES = """
            SELECT f.id,
                   pf.nome AS title,
                   TRIM(BOTH ' • ' FROM CONCAT(COALESCE(c.nome, ''), ' • ', COALESCE(pc.email, ''))) AS subtitle,
                   TRUE AS active
              FROM rh.funcionarios f
              JOIN pessoas.fisicas pf ON pf.pessoa_id = f.pessoa_id
              LEFT JOIN lookup.cargos c ON c.id = f.cargo_id
              LEFT JOIN pessoas.contatos pc ON pc.pessoa_id = f.pessoa_id
             WHERE LOWER(pf.nome) LIKE LOWER(?) ESCAPE '\\'
                OR LOWER(COALESCE(c.nome, '')) LIKE LOWER(?) ESCAPE '\\'
                OR LOWER(COALESCE(pc.email, '')) LIKE LOWER(?) ESCAPE '\\'
             ORDER BY pf.nome ASC
             LIMIT ?
            """;

    private static final String SQL_SEARCH_USERS = """
            SELECT u.id,
                   u.login AS title,
                   COALESCE(pf.nome, 'Sem vínculo de funcionário') AS subtitle,
                   COALESCE(u.ativo, TRUE) AS active
              FROM sistema.usuarios u
              LEFT JOIN rh.funcionarios f ON f.usuario_sistema_id = u.id
              LEFT JOIN pessoas.fisicas pf ON pf.pessoa_id = f.pessoa_id
             WHERE LOWER(u.login) LIKE LOWER(?) ESCAPE '\\'
                OR LOWER(COALESCE(pf.nome, '')) LIKE LOWER(?) ESCAPE '\\'
                OR EXISTS (
                    SELECT 1
                      FROM sistema.usuarios_grupos ug
                      JOIN sistema.grupos_acesso ga ON ga.id = ug.grupo_id
                     WHERE ug.usuario_id = u.id
                       AND LOWER(ga.nome) LIKE LOWER(?) ESCAPE '\\'
                )
             ORDER BY u.login ASC
             LIMIT ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public GlobalSearchJdbcRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<GlobalSearchItemDTO> searchStudents(String rawTerm, int limit) {
        String pattern = toContainsPattern(rawTerm);
        return jdbcTemplate.query(
                SQL_SEARCH_STUDENTS,
                (rs, rowNum) -> new GlobalSearchItemDTO(
                        rs.getLong("id"),
                        SearchCategory.STUDENTS,
                        rs.getString("title"),
                        normalizeSubtitle(rs.getString("subtitle")),
                        rs.getBoolean("active")
                ),
                pattern, pattern, pattern, limit
        );
    }

    public List<GlobalSearchItemDTO> searchWorkshops(String rawTerm, int limit) {
        String pattern = toContainsPattern(rawTerm);
        return jdbcTemplate.query(
                SQL_SEARCH_WORKSHOPS,
                (rs, rowNum) -> new GlobalSearchItemDTO(
                        rs.getLong("id"),
                        SearchCategory.WORKSHOPS,
                        rs.getString("title"),
                        normalizeSubtitle(rs.getString("subtitle")),
                        rs.getBoolean("active")
                ),
                pattern, limit
        );
    }

    public List<GlobalSearchItemDTO> searchEmployees(String rawTerm, int limit) {
        String pattern = toContainsPattern(rawTerm);
        return jdbcTemplate.query(
                SQL_SEARCH_EMPLOYEES,
                (rs, rowNum) -> new GlobalSearchItemDTO(
                        rs.getLong("id"),
                        SearchCategory.EMPLOYEES,
                        rs.getString("title"),
                        normalizeSubtitle(rs.getString("subtitle")),
                        rs.getBoolean("active")
                ),
                pattern, pattern, pattern, limit
        );
    }

    public List<GlobalSearchItemDTO> searchUsers(String rawTerm, int limit) {
        String pattern = toContainsPattern(rawTerm);
        return jdbcTemplate.query(
                SQL_SEARCH_USERS,
                (rs, rowNum) -> new GlobalSearchItemDTO(
                        rs.getLong("id"),
                        SearchCategory.USERS,
                        rs.getString("title"),
                        normalizeSubtitle(rs.getString("subtitle")),
                        rs.getBoolean("active")
                ),
                pattern, pattern, pattern, limit
        );
    }

    public static String toContainsPattern(String rawTerm) {
        String escaped = rawTerm
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private static String normalizeSubtitle(String value) {
        return value == null ? "" : value.trim();
    }
}
