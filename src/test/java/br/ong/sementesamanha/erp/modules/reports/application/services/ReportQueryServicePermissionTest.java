package br.ong.sementesamanha.erp.modules.reports.application.services;

import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.security.SecurityRoles;
import br.ong.sementesamanha.erp.modules.education.infraestructure.security.UserDetailsImpl;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportQueryRequestDTO;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.ReportCatalog;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.ReportJdbcRepository;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.AttendanceDatasetProvider;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.EmployeesDatasetProvider;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.StudentsDatasetProvider;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.WorkshopsDatasetProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportQueryServicePermissionTest {

    @Mock
    private ReportJdbcRepository reportJdbcRepository;

    private ReportCatalog catalog;
    private ReportQueryService service;

    @BeforeEach
    void setUp() {
        catalog = new ReportCatalog(List.of(
                new StudentsDatasetProvider(),
                new AttendanceDatasetProvider(),
                new WorkshopsDatasetProvider(),
                new EmployeesDatasetProvider()
        ));
        service = new ReportQueryService(catalog, reportJdbcRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateWithRoles(String... roles) {
        User user = new User();
        user.setId(1L);
        user.setLogin("tester");
        var authorities = java.util.Arrays.stream(roles)
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                .toList();
        var auth = new UsernamePasswordAuthenticationToken(new UserDetailsImpl(user), null, authorities);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void metadataShouldOnlyExposeDatasetsAndColumnsAllowedByRoles() {
        authenticateWithRoles(SecurityRoles.VISUALIZAR_RELATORIOS, SecurityRoles.VISUALIZAR_ALUNOS);

        var metadata = catalog.getMetadata();
        assertEquals(1, metadata.datasets().size());

        var studentsMeta = metadata.datasets().get(0);
        assertEquals("STUDENTS", studentsMeta.key());

        var colKeys = studentsMeta.columns().stream().map(c -> c.key()).toList();
        assertTrue(colKeys.contains("nome"));
        assertFalse(colKeys.contains("celular"));
        assertFalse(colKeys.contains("dataNascimento"));
        assertFalse(colKeys.contains("tomaMedicamento"));
        assertFalse(colKeys.contains("rendaFamiliar"));
        assertFalse(studentsMeta.defaultColumns().contains("celular"));

        var filterKeys = studentsMeta.filters().stream().map(f -> f.key()).toList();
        assertTrue(filterKeys.contains("nome"));
        assertFalse(filterKeys.contains("bairro"));
        assertFalse(filterKeys.contains("rendaFamiliarMin"));
    }

    @Test
    void previewShouldDenyUnauthorizedDatasetAndRestrictedColumnsOrFilters() {
        authenticateWithRoles(SecurityRoles.VISUALIZAR_RELATORIOS, SecurityRoles.VISUALIZAR_ALUNOS);

        assertThrows(AccessDeniedException.class, () -> service.preview(
                new ReportQueryRequestDTO("WORKSHOPS", List.of("id"), Map.of(), null, null, 0, 10)));

        assertThrows(AccessDeniedException.class, () -> service.preview(
                new ReportQueryRequestDTO("STUDENTS", List.of("id", "celular"), Map.of(), null, null, 0, 10)));

        assertThrows(AccessDeniedException.class, () -> service.preview(
                new ReportQueryRequestDTO("STUDENTS", List.of("id", "tomaMedicamento"), Map.of(), null, null, 0, 10)));

        assertThrows(AccessDeniedException.class, () -> service.preview(
                new ReportQueryRequestDTO("STUDENTS", List.of("id"), Map.of("rendaFamiliarMin", 1000), null, null, 0, 10)));
    }

    @Test
    void previewWithDefaultColumnsShouldFilterRestrictedDefaultColumns() {
        authenticateWithRoles(SecurityRoles.VISUALIZAR_RELATORIOS, SecurityRoles.VISUALIZAR_ALUNOS);
        when(reportJdbcRepository.count(any(), any())).thenReturn(0L);
        when(reportJdbcRepository.queryPage(any(), anyList(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of());

        var result = service.preview(new ReportQueryRequestDTO("STUDENTS", null, Map.of(), null, null, 0, 10));
        var colKeys = result.columns().stream().map(c -> c.key()).toList();
        assertFalse(colKeys.contains("celular"));
        assertTrue(colKeys.contains("nome"));
    }
}
