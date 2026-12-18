package br.ong.sementesamanha.erp.modules.reports.application.services;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.SaveReportTemplateRequestDTO;
import br.ong.sementesamanha.erp.modules.reports.domain.entities.SavedReportTemplate;
import br.ong.sementesamanha.erp.modules.reports.infraestructure.repositories.SavedReportTemplateRepository;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.ReportCatalog;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.definitions.StudentsDatasetProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportTemplateServiceTest {

    @Mock
    private SavedReportTemplateRepository repository;

    private ReportTemplateService service;

    @BeforeEach
    void setUp() {
        service = new ReportTemplateService(repository, new ReportCatalog(List.of(new StudentsDatasetProvider())));
    }

    @Test
    void createShouldPersistValidTemplate() {
        when(repository.save(any(SavedReportTemplate.class))).thenAnswer(inv -> {
            SavedReportTemplate saved = inv.getArgument(0);
            saved.setId(7L);
            saved.setCreatedBy(1L);
            return saved;
        });

        var result = service.create(new SaveReportTemplateRequestDTO(
                "Alunos Ativos",
                "Lista simples",
                "STUDENTS",
                List.of("id", "nome"),
                Map.of("ativo", true),
                "nome",
                "ASC",
                true
        ), 1L);

        assertEquals(7L, result.id());
        assertEquals("Alunos Ativos", result.name());
        assertTrue(result.shared());
        assertTrue(result.owner());
    }

    @Test
    void updateAndDeleteShouldRejectNonOwner() {
        SavedReportTemplate existing = new SavedReportTemplate();
        existing.setId(9L);
        existing.setCreatedBy(10L);
        when(repository.findById(9L)).thenReturn(Optional.of(existing));

        var req = new SaveReportTemplateRequestDTO(
                "Tentativa", null, "STUDENTS", List.of("id"), Map.of(), null, null, false
        );

        assertThrows(AccessDeniedException.class, () -> service.update(9L, req, 99L));
        assertThrows(AccessDeniedException.class, () -> service.delete(9L, 99L));
        verify(repository, never()).delete(any());
    }
}
