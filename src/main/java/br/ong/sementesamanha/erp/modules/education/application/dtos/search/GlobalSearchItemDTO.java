package br.ong.sementesamanha.erp.modules.education.application.dtos.search;

/**
 * Item resumido retornado pela pesquisa global sem carregamento completo de grafos JPA.
 */
public record GlobalSearchItemDTO(
        Long id,
        SearchCategory category,
        String title,
        String subtitle,
        boolean active
) {
}
