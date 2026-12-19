package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.StudentAttendedSessionDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.StudentWorkshopDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.IndividualPerson;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Workshop;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopEnrollment;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopSession;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.IndividualPersonMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.StudentMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentGuardianRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopEnrollmentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopSessionRepository;
import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentServicePaginationTest {

    @Mock
    private StudentRepository studentRepository;
    @Mock
    private IndividualPersonService personService;
    @Mock
    private LegalGuardianService legalGuardianService;
    @Mock
    private StudentGuardianRepository studentGuardianRepository;
    @Mock
    private WorkshopEnrollmentRepository workshopEnrollmentRepository;
    @Mock
    private WorkshopSessionRepository workshopSessionRepository;
    @Mock
    private StudentMapper studentMapper;
    @Mock
    private IndividualPersonMapper individualPersonMapper;

    @InjectMocks
    private StudentService service;

    @Test
    void getStudentWorkshopsShouldReturnPagedWorkshops() {
        Workshop workshop = new Workshop();
        workshop.setId(5L);
        workshop.setName("Informática");

        WorkshopEnrollment enrollment = new WorkshopEnrollment();
        enrollment.setWorkshop(workshop);
        enrollment.setActive(true);
        enrollment.setCreatedAt(LocalDateTime.of(2026, 2, 10, 9, 0));

        PageRequest pageable = PageRequest.of(0, 5);
        when(studentRepository.existsById(1L)).thenReturn(true);
        when(workshopEnrollmentRepository.findByStudentIdAndActiveTrueOrderByCreatedAtDesc(1L, pageable))
                .thenReturn(new PageImpl<>(List.of(enrollment), pageable, 1));

        PagedResponseDTO<StudentWorkshopDTO> result = service.getStudentWorkshops(1L, pageable);

        assertEquals(1, result.content().size());
        assertEquals("Informática", result.content().getFirst().workshopName());
        assertEquals(5L, result.content().getFirst().workshopId());
    }

    @Test
    void getStudentAttendedSessionsShouldReturnPagedSessions() {
        Workshop workshop = new Workshop();
        workshop.setId(5L);
        workshop.setName("Informática");

        IndividualPerson person = new IndividualPerson();
        person.setPersonName("Prof. Carlos");
        Employee educator = new Employee();
        educator.setPerson(person);

        WorkshopSession session = new WorkshopSession();
        session.setId(99L);
        session.setWorkshop(workshop);
        session.setDescription("Aula de planilhas");
        session.setResponsibleEducator(educator);
        session.setCreatedAt(LocalDateTime.of(2026, 3, 1, 14, 0));

        PageRequest pageable = PageRequest.of(0, 5);
        when(studentRepository.existsById(1L)).thenReturn(true);
        when(workshopSessionRepository.findAttendedSessionsByStudentId(1L, pageable))
                .thenReturn(new PageImpl<>(List.of(session), pageable, 1));

        PagedResponseDTO<StudentAttendedSessionDTO> result = service.getStudentAttendedSessions(1L, pageable);

        assertEquals(1, result.content().size());
        assertEquals(99L, result.content().getFirst().sessionId());
        assertEquals("Prof. Carlos", result.content().getFirst().responsibleEducatorName());
        assertEquals("Informática", result.content().getFirst().workshopName());
    }

    @Test
    void getStudentWorkshopsShouldThrowWhenStudentDoesNotExist() {
        when(studentRepository.existsById(999L)).thenReturn(false);

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.getStudentWorkshops(999L, PageRequest.of(0, 5))
        );
    }
}
