package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.employee.EmployeePreviewResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.WorkshopPreviewResponseDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Workshop;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.EmployeeMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.UserMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.WorkshopMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.AccessGroupRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopEnrollmentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopSessionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PreviewSearchFiltersTest {

    @Mock private WorkshopRepository workshopRepository;
    @Mock private WorkshopSessionRepository sessionRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private StudentRepository studentRepository;
    @Mock private WorkshopEnrollmentRepository enrollmentRepository;
    @Mock private WorkshopMapper workshopMapper;
    @Mock private FileStorageService fileStorageService;
    @InjectMocks private WorkshopService workshopService;

    @Mock private IndividualPersonService personService;
    @Mock private UserRepository userRepository;
    @Mock private LookupService lookupService;
    @Mock private EmployeeMapper employeeMapper;
    @InjectMocks private EmployeeService employeeService;

    @Mock private AccessGroupRepository accessGroupRepository;
    @Mock private UserMapper userMapper;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private SecurePasswordGenerator passwordGenerator;
    @Mock private EmailService emailService;
    @InjectMocks private UserService userService;

    @Test
    void workshopPreview_usesSearchOnlyWhenMinLengthMet() {
        PageRequest pageable = PageRequest.of(0, 10);
        Workshop w = new Workshop();
        when(workshopRepository.findByNameContainingIgnoreCase("info", pageable))
                .thenReturn(new PageImpl<>(List.of(w), pageable, 1));
        when(workshopMapper.toPreview(w)).thenReturn(mock(WorkshopPreviewResponseDTO.class));

        PagedResponseDTO<WorkshopPreviewResponseDTO> result = workshopService.getAllPreviews(" info ", pageable);

        assertEquals(1, result.content().size());
        verify(workshopRepository).findByNameContainingIgnoreCase("info", pageable);
        verify(workshopRepository, never()).findAll(pageable);
    }

    @Test
    void employeePreview_ignoresShortSearchTerm() {
        PageRequest pageable = PageRequest.of(0, 10);
        Employee emp = new Employee();
        when(employeeRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(emp), pageable, 1));
        when(employeeMapper.toPreview(emp)).thenReturn(mock(EmployeePreviewResponseDTO.class));

        PagedResponseDTO<EmployeePreviewResponseDTO> result = employeeService.getAllPreviews("a", pageable);

        assertEquals(1, result.content().size());
        verify(employeeRepository).findAll(pageable);
        verify(employeeRepository, never()).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void userFindAll_usesSpecificationWhenSearchProvided() {
        PageRequest pageable = PageRequest.of(0, 10);
        User user = new User();
        user.setId(1L);
        when(userRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(user), pageable, 1));
        when(employeeRepository.findAllBySystemUserIdIn(List.of(1L))).thenReturn(List.of());
        when(userMapper.toDTO(eq(user), isNull())).thenReturn(mock(UserDTO.class));

        PagedResponseDTO<UserDTO> result = userService.findAll("artur", pageable);

        assertEquals(1, result.content().size());
        verify(userRepository).findAll(any(Specification.class), eq(pageable));
        verify(userRepository, never()).findAll(pageable);
    }
}
