package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.WorkshopParticipantResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.WorkshopPreviewResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.WorkshopSessionDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Workshop;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopEnrollment;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopSession;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.WorkshopMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopEnrollmentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkshopServicePaginationTest {

    @Mock
    private WorkshopRepository workshopRepository;
    @Mock
    private WorkshopSessionRepository sessionRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private StudentRepository studentRepository;
    @Mock
    private WorkshopEnrollmentRepository enrollmentRepository;
    @Mock
    private WorkshopMapper workshopMapper;
    @Mock
    private FileStorageService fileStorageService;

    private WorkshopService service;

    @BeforeEach
    void setUp() {
        service = new WorkshopService(
                workshopRepository,
                sessionRepository,
                employeeRepository,
                studentRepository,
                enrollmentRepository,
                workshopMapper,
                fileStorageService
        );
    }

    @Test
    void getAllPreviewsShouldReturnPagedResponse() {
        Workshop w = new Workshop();
        w.setId(1L);
        var pageable = PageRequest.of(0, 10);
        var dto = new WorkshopPreviewResponseDTO(1L, "Música", 20, true, 3);

        when(workshopRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(w), pageable, 15));
        when(workshopMapper.toPreview(w)).thenReturn(dto);

        var result = service.getAllPreviews(pageable);
        assertEquals(1, result.content().size());
        assertEquals(15L, result.totalElements());
        assertEquals(2, result.totalPages());
    }

    @Test
    void getWorkshopSessionsShouldReturnPagedResponse() {
        WorkshopSession s = new WorkshopSession();
        s.setId(5L);
        var pageable = PageRequest.of(1, 5);
        var dto = new WorkshopSessionDTO(5L, "Aula 1", null, 2L, "Prof", 8, List.of(), 1L);

        when(sessionRepository.findByWorkshopIdAndActiveTrueOrderByCreatedAtDesc(1L, pageable))
                .thenReturn(new PageImpl<>(List.of(s), pageable, 12));
        when(workshopMapper.toSessionDTO(s)).thenReturn(dto);

        var result = service.getWorkshopSessions(1L, pageable);
        assertEquals(1, result.content().size());
        assertEquals(1, result.page());
        assertEquals(12L, result.totalElements());
        assertEquals(3, result.totalPages());
    }

    @Test
    void getWorkshopEnrollmentsShouldReturnPagedResponse() {
        WorkshopEnrollment e = new WorkshopEnrollment();
        e.setId(9L);
        var pageable = PageRequest.of(0, 10);
        var dto = new WorkshopParticipantResponseDTO(9L, 1L, 4L, "Aluno Teste");

        when(enrollmentRepository.findByWorkshopIdOrderByCreatedAtDesc(1L, pageable))
                .thenReturn(new PageImpl<>(List.of(e), pageable, 11));
        when(workshopMapper.toParticipantDTO(e)).thenReturn(dto);

        var result = service.getWorkshopEnrollments(1L, pageable);
        assertEquals(1, result.content().size());
        assertEquals(0, result.page());
        assertEquals(11L, result.totalElements());
        assertEquals(2, result.totalPages());
    }
}
