package br.ong.sementesamanha.erp.modules.education.application.dtos.search;

import java.util.List;

/**
 * Resposta agrupada da pesquisa global por categoria de entidade.
 */
public record GlobalSearchResponseDTO(
        List<GlobalSearchItemDTO> students,
        List<GlobalSearchItemDTO> workshops,
        List<GlobalSearchItemDTO> employees,
        List<GlobalSearchItemDTO> users
) {
    public int totalCount() {
        return students.size() + workshops.size() + employees.size() + users.size();
    }
}
