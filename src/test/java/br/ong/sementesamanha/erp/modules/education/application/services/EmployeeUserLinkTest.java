package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.LookupDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.employee.CreateEmployeeDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.employee.UpdateEmployeeDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.person.IndividualPersonDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.IndividualPerson;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.enums.LookupTypeEnum;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.AccessGroupMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.EmployeeMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.IndividualPersonMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.UserMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.AccessGroupRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import br.ong.sementesamanha.erp.shared.exceptions.ConflictException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeUserLinkTest {

    @Mock private EmployeeRepository employeeRepository;
    @Mock private IndividualPersonService personService;
    @Mock private IndividualPersonMapper personMapper;
    @Mock private EmployeeMapper employeeMapper;
    @Mock private LookupService lookupService;
    @Mock private UserRepository userRepository;
    @Mock private AccessGroupRepository accessGroupRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private SecurePasswordGenerator passwordGenerator;
    @Mock private EmailService emailService;

    @Test
    void userServiceFindAllPopulatesLinkedEmployeeIdAndName() {
        UserMapper userMapper = new UserMapper(new AccessGroupMapper());
        UserService userService = new UserService(
                userRepository, accessGroupRepository, employeeRepository,
                userMapper, passwordEncoder, passwordGenerator, emailService
        );

        User u1 = new User();
        u1.setId(1L);
        u1.setLogin("ana");
        u1.setActive(true);

        User u2 = new User();
        u2.setId(2L);
        u2.setLogin("sem-vinculo");
        u2.setActive(true);

        IndividualPerson person = new IndividualPerson();
        person.setPersonName("Ana Paula");
        Employee emp = new Employee();
        emp.setId(10L);
        emp.setPerson(person);
        emp.setSystemUser(u1);

        PageRequest pageable = PageRequest.of(0, 10);
        when(userRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(u1, u2), pageable, 2));
        when(employeeRepository.findAllBySystemUserIdIn(List.of(1L, 2L))).thenReturn(List.of(emp));

        PagedResponseDTO<UserDTO> response = userService.findAll(pageable);

        assertEquals(10L, response.content().get(0).employeeId());
        assertEquals("Ana Paula", response.content().get(0).employeeName());
        assertNull(response.content().get(1).employeeId());
        assertNull(response.content().get(1).employeeName());
    }

    @Test
    void employeeServiceRejectsDuplicateUserLinkOnCreateAndUpdateButAllowsSameEmployee() {
        EmployeeService employeeService = new EmployeeService(
                employeeRepository, personService, personMapper, userRepository, lookupService, employeeMapper
        );

        User user = new User();
        user.setId(5L);
        Employee existing = new Employee();
        existing.setId(99L);
        existing.setSystemUser(user);

        when(lookupService.getLookupAsMap(LookupTypeEnum.POSITION)).thenReturn(Map.of(1L, new LookupDTO(1L, "PROFESSOR", "Professor")));
        when(employeeRepository.findBySystemUserId(5L)).thenReturn(Optional.of(existing));

        CreateEmployeeDTO createDto = new CreateEmployeeDTO(mock(IndividualPersonDTO.class), 1L, 5L);
        assertThrows(ConflictException.class, () -> employeeService.create(createDto));

        Employee other = new Employee();
        other.setId(100L);
        when(employeeRepository.findById(100L)).thenReturn(Optional.of(other));
        UpdateEmployeeDTO updateOtherDto = new UpdateEmployeeDTO(null, null, 5L);
        assertThrows(ConflictException.class, () -> employeeService.update(100L, updateOtherDto));

        when(employeeRepository.findById(99L)).thenReturn(Optional.of(existing));
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(inv -> inv.getArgument(0));
        UpdateEmployeeDTO updateSameDto = new UpdateEmployeeDTO(null, 1L, 5L);
        Employee updated = employeeService.update(99L, updateSameDto);
        assertEquals(5L, updated.getSystemUser().getId());
    }
}
