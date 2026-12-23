package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.search.GlobalSearchResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.search.SearchCategory;
import br.ong.sementesamanha.erp.modules.education.application.services.GlobalSearchService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint leve de pesquisa global para alimentar o acesso rapido e a tela de resultados.
 */
@RestController
@RequestMapping("/search")
public class GlobalSearchController {

    private final GlobalSearchService globalSearchService;

    public GlobalSearchController(GlobalSearchService globalSearchService) {
        this.globalSearchService = globalSearchService;
    }

    @GetMapping
    public ResponseEntity<GlobalSearchResponseDTO> search(
            @RequestParam String q,
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(required = false) SearchCategory category
    ) {
        return ResponseEntity.ok(globalSearchService.search(q, limit, category));
    }
}
