package br.ong.sementesamanha.erp.modules.reports.application.services;

import br.ong.sementesamanha.erp.modules.education.infraestructure.security.SecurityRoles;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.DatasetMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetKey;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Centraliza a politica de acesso a datasets, colunas e filtros de relatorios
 * conforme as roles de visualizacao e LGPD (dados pessoais e sensiveis).
 */
public final class ReportPermissionPolicy {

    private static final Map<DatasetKey, String> DATASET_REQUIRED_ROLE = Map.of(
            DatasetKey.STUDENTS, SecurityRoles.VISUALIZAR_ALUNOS,
            DatasetKey.WORKSHOPS, SecurityRoles.VISUALIZAR_OFICINAS,
            DatasetKey.ATTENDANCE, SecurityRoles.VISUALIZAR_OFICINAS,
            DatasetKey.EMPLOYEES, SecurityRoles.VISUALIZAR_FUNCIONARIOS
    );

    private static final Set<String> STUDENT_PERSONAL_COLUMNS = Set.of(
            "dataNascimento", "bairro", "cidade", "celular", "possuiWhatsapp"
    );

    private static final Set<String> STUDENT_PERSONAL_FILTERS = Set.of(
            "bairro"
    );

    private static final Set<String> STUDENT_SENSITIVE_COLUMNS = Set.of(
            "raca", "tomaMedicamento", "fazAcompanhamentoMedico",
            "rendaFamiliar", "tipoMoradia", "estadoCivilPais"
    );

    private static final Set<String> STUDENT_SENSITIVE_FILTERS = Set.of(
            "racaId", "tomaMedicamento", "fazAcompanhamentoMedico",
            "rendaFamiliarMin", "rendaFamiliarMax", "tipoMoradiaId", "estadoCivilPaisId"
    );

    private ReportPermissionPolicy() {}

    public static boolean canAccessDataset(DatasetKey key) {
        if (SecurityRoles.getAuthenticatedUser() == null) {
            return true;
        }
        String requiredRole = DATASET_REQUIRED_ROLE.get(key);
        return requiredRole == null || SecurityRoles.hasAnyRole(requiredRole);
    }

    public static void assertCanAccessDataset(DatasetKey key) {
        if (!canAccessDataset(key)) {
            throw new AccessDeniedException("Você não tem permissão para acessar o relatório: " + key.key());
        }
    }

    public static boolean isColumnAllowed(DatasetKey key, String columnKey) {
        if (SecurityRoles.getAuthenticatedUser() == null || key != DatasetKey.STUDENTS) {
            return true;
        }
        if (STUDENT_PERSONAL_COLUMNS.contains(columnKey)) {
            return SecurityRoles.hasAnyRole(SecurityRoles.VISUALIZAR_DADOS_PESSOAIS_ALUNOS);
        }
        if (STUDENT_SENSITIVE_COLUMNS.contains(columnKey)) {
            return SecurityRoles.hasAnyRole(SecurityRoles.VISUALIZAR_DADOS_SENSIVEIS_ALUNOS);
        }
        return true;
    }

    public static boolean isFilterAllowed(DatasetKey key, String filterKey) {
        if (SecurityRoles.getAuthenticatedUser() == null || key != DatasetKey.STUDENTS) {
            return true;
        }
        if (STUDENT_PERSONAL_FILTERS.contains(filterKey)) {
            return SecurityRoles.hasAnyRole(SecurityRoles.VISUALIZAR_DADOS_PESSOAIS_ALUNOS);
        }
        if (STUDENT_SENSITIVE_FILTERS.contains(filterKey)) {
            return SecurityRoles.hasAnyRole(SecurityRoles.VISUALIZAR_DADOS_SENSIVEIS_ALUNOS);
        }
        return true;
    }

    public static void assertFiltersAllowed(DatasetKey key, Map<String, Object> filters) {
        if (filters == null || filters.isEmpty() || SecurityRoles.getAuthenticatedUser() == null) {
            return;
        }
        for (Map.Entry<String, Object> entry : filters.entrySet()) {
            if (entry.getValue() != null && !String.valueOf(entry.getValue()).isBlank()
                    && !isFilterAllowed(key, entry.getKey())) {
                throw new AccessDeniedException(
                        "Você não tem permissão para filtrar pelo campo: " + entry.getKey()
                );
            }
        }
    }

    public static void assertColumnsAllowed(DatasetKey key, List<String> columnKeys) {
        if (columnKeys == null || SecurityRoles.getAuthenticatedUser() == null) {
            return;
        }
        for (String columnKey : columnKeys) {
            if (!isColumnAllowed(key, columnKey)) {
                throw new AccessDeniedException(
                        "Você não tem permissão para visualizar a coluna: " + columnKey
                );
            }
        }
    }

    public static DatasetMetadataDTO filterMetadata(DatasetKey key, DatasetMetadataDTO metadata) {
        return new DatasetMetadataDTO(
                metadata.key(),
                metadata.label(),
                metadata.description(),
                metadata.defaultColumns().stream()
                        .filter(col -> isColumnAllowed(key, col))
                        .toList(),
                metadata.columns().stream()
                        .filter(col -> isColumnAllowed(key, col.key()))
                        .toList(),
                metadata.filters().stream()
                        .filter(filter -> isFilterAllowed(key, filter.key()))
                        .toList()
        );
    }
}
