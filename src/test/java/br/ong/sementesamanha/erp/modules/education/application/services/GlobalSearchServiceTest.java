package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.search.GlobalSearchItemDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.search.GlobalSearchResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.search.SearchCategory;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.jdbc.GlobalSearchJdbcRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.security.SecurityRoles;
import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GlobalSearchServiceTest {

    @Mock
    private GlobalSearchJdbcRepository searchRepository;

    @InjectMocks
    private GlobalSearchService service;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void search_throwsBusinessExceptionWhenQueryTooShortOrBlank() {
        authenticateWithRoles(SecurityRoles.ADMIN);

        assertThrows(BusinessException.class, () -> service.search(" ", 5, null));
        assertThrows(BusinessException.class, () -> service.search("a", 5, null));
        verifyNoInteractions(searchRepository);
    }

    @Test
    void search_onlyQueriesCategoriesPermittedToAuthenticatedUser() {
        authenticateWithRoles(SecurityRoles.VISUALIZAR_ALUNOS);

        GlobalSearchItemDTO student = new GlobalSearchItemDTO(1L, SearchCategory.STUDENTS, "Maria", "Rosangela", true);
        when(searchRepository.searchStudents("maria", 5)).thenReturn(List.of(student));

        GlobalSearchResponseDTO response = service.search("  maria ", 5, null);

        assertEquals(1, response.students().size());
        assertTrue(response.workshops().isEmpty());
        assertTrue(response.employees().isEmpty());
        assertTrue(response.users().isEmpty());
        assertEquals(1, response.totalCount());

        verify(searchRepository).searchStudents("maria", 5);
        verify(searchRepository, never()).searchWorkshops(anyString(), anyInt());
        verify(searchRepository, never()).searchEmployees(anyString(), anyInt());
        verify(searchRepository, never()).searchUsers(anyString(), anyInt());
    }

    @Test
    void search_clampsLimitAndFiltersByCategoryWhenAdmin() {
        authenticateWithRoles(SecurityRoles.ADMIN);

        when(searchRepository.searchWorkshops("info", 20)).thenReturn(List.of());

        GlobalSearchResponseDTO response = service.search("info", 99, SearchCategory.WORKSHOPS);

        assertEquals(0, response.totalCount());
        verify(searchRepository).searchWorkshops("info", GlobalSearchService.MAX_CATEGORY_LIMIT);
        verify(searchRepository, never()).searchStudents(anyString(), anyInt());
        verify(searchRepository, never()).searchEmployees(anyString(), anyInt());
        verify(searchRepository, never()).searchUsers(anyString(), anyInt());
    }

    private void authenticateWithRoles(String... roles) {
        List<SimpleGrantedAuthority> authorities = Arrays.stream(roles)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken("tester", "pwd", authorities);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
