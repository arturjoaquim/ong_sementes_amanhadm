package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.search.GlobalSearchItemDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.search.GlobalSearchResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.search.SearchCategory;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.jdbc.GlobalSearchJdbcRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.security.SecurityRoles;
import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Orquestra a pesquisa global respeitando tamanho minimo de termo, limites por categoria
 * e permissoes do usuario autenticado.
 */
@Service
public class GlobalSearchService {

    public static final int MIN_QUERY_LENGTH = 2;
    public static final int DEFAULT_CATEGORY_LIMIT = 5;
    public static final int MAX_CATEGORY_LIMIT = 20;

    private final GlobalSearchJdbcRepository searchRepository;

    public GlobalSearchService(GlobalSearchJdbcRepository searchRepository) {
        this.searchRepository = searchRepository;
    }

    @Transactional(readOnly = true)
    public GlobalSearchResponseDTO search(String rawQuery, int requestedLimit, SearchCategory category) {
        String normalizedQuery = normalizeAndValidateQuery(rawQuery);
        int safeLimit = clampLimit(requestedLimit);

        List<GlobalSearchItemDTO> students = shouldSearch(category, SearchCategory.STUDENTS, SecurityRoles.VISUALIZAR_ALUNOS)
                ? searchRepository.searchStudents(normalizedQuery, safeLimit)
                : List.of();

        List<GlobalSearchItemDTO> workshops = shouldSearch(category, SearchCategory.WORKSHOPS, SecurityRoles.VISUALIZAR_OFICINAS)
                ? searchRepository.searchWorkshops(normalizedQuery, safeLimit)
                : List.of();

        List<GlobalSearchItemDTO> employees = shouldSearch(category, SearchCategory.EMPLOYEES, SecurityRoles.VISUALIZAR_FUNCIONARIOS)
                ? searchRepository.searchEmployees(normalizedQuery, safeLimit)
                : List.of();

        List<GlobalSearchItemDTO> users = shouldSearch(category, SearchCategory.USERS, SecurityRoles.VISUALIZAR_USUARIOS)
                ? searchRepository.searchUsers(normalizedQuery, safeLimit)
                : List.of();

        return new GlobalSearchResponseDTO(students, workshops, employees, users);
    }

    private String normalizeAndValidateQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.trim().length() < MIN_QUERY_LENGTH) {
            throw new BusinessException("O termo de busca deve conter pelo menos " + MIN_QUERY_LENGTH + " caracteres.");
        }
        return rawQuery.trim();
    }

    private int clampLimit(int requestedLimit) {
        return Math.min(Math.max(1, requestedLimit), MAX_CATEGORY_LIMIT);
    }

    private boolean shouldSearch(SearchCategory requestedCategory, SearchCategory targetCategory, String requiredRole) {
        if (requestedCategory != null && requestedCategory != targetCategory) {
            return false;
        }
        return SecurityRoles.hasAnyRole(requiredRole, SecurityRoles.ADMIN);
    }
}
