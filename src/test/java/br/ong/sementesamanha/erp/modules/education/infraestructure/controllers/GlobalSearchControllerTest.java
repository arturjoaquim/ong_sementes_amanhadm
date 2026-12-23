package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.search.GlobalSearchItemDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.search.GlobalSearchResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.search.SearchCategory;
import br.ong.sementesamanha.erp.modules.education.application.services.GlobalSearchService;
import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import br.ong.sementesamanha.erp.shared.exceptions.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class GlobalSearchControllerTest {

    @Mock
    private GlobalSearchService globalSearchService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        GlobalSearchController controller = new GlobalSearchController(globalSearchService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void search_returnsGroupedResults() throws Exception {
        GlobalSearchItemDTO employee = new GlobalSearchItemDTO(
                10L, SearchCategory.EMPLOYEES, "Artur", "Professor • artur@gmail.com", true);
        GlobalSearchResponseDTO response = new GlobalSearchResponseDTO(
                List.of(), List.of(), List.of(employee), List.of());

        when(globalSearchService.search("artur", 5, null)).thenReturn(response);

        mockMvc.perform(get("/search").param("q", "artur"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employees[0].id").value(10))
                .andExpect(jsonPath("$.employees[0].title").value("Artur"))
                .andExpect(jsonPath("$.employees[0].category").value("EMPLOYEES"));
    }

    @Test
    void search_returnsUnprocessableEntityWhenServiceRejectsShortTerm() throws Exception {
        when(globalSearchService.search("a", 5, null))
                .thenThrow(new BusinessException("O termo de busca deve conter pelo menos 2 caracteres."));

        mockMvc.perform(get("/search").param("q", "a"))
                .andExpect(status().isUnprocessableEntity());
    }
}
