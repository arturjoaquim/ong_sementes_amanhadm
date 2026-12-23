package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.LoginDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.IndividualPerson;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.AccessGroupMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.UserMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.context.SecurityContextRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceEmployeeLinkTest {

    @Mock private AuthenticationManager authenticationManager;
    @Mock private UserRepository userRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private SecurityContextRepository securityContextRepository;
    @Mock private LoginAttemptService loginAttemptService;

    @Test
    void loginAndGetCurrentUserPopulateLinkedEmployeeIdAndName() {
        UserMapper userMapper = new UserMapper(new AccessGroupMapper());
        AuthService authService = new AuthService(
                authenticationManager,
                userRepository,
                employeeRepository,
                securityContextRepository,
                userMapper,
                loginAttemptService
        );

        User user = new User();
        user.setId(7L);
        user.setLogin("prof.carlos");
        user.setActive(true);

        IndividualPerson person = new IndividualPerson();
        person.setPersonName("Carlos Silva");
        Employee employee = new Employee();
        employee.setId(33L);
        employee.setPerson(person);
        employee.setSystemUser(user);

        when(authenticationManager.authenticate(any())).thenReturn(mock(Authentication.class));
        when(userRepository.findByLogin("prof.carlos")).thenReturn(Optional.of(user));
        when(employeeRepository.findBySystemUserId(7L)).thenReturn(Optional.of(employee));

        UserDTO loginDto = authService.login(
                new LoginDTO("prof.carlos", "Secret@123"),
                mock(HttpServletRequest.class),
                mock(HttpServletResponse.class)
        );
        assertEquals(33L, loginDto.employeeId());
        assertEquals("Carlos Silva", loginDto.employeeName());

        UserDTO meDto = authService.getCurrentUser("prof.carlos");
        assertEquals(33L, meDto.employeeId());
        assertEquals("Carlos Silva", meDto.employeeName());
    }

    @Test
    void getCurrentUserReturnsNullEmployeeWhenUserHasNoLinkedEmployee() {
        UserMapper userMapper = new UserMapper(new AccessGroupMapper());
        AuthService authService = new AuthService(
                authenticationManager,
                userRepository,
                employeeRepository,
                securityContextRepository,
                userMapper,
                loginAttemptService
        );

        User user = new User();
        user.setId(8L);
        user.setLogin("admin");
        user.setActive(true);

        when(userRepository.findByLogin("admin")).thenReturn(Optional.of(user));
        when(employeeRepository.findBySystemUserId(8L)).thenReturn(Optional.empty());

        UserDTO meDto = authService.getCurrentUser("admin");
        assertNull(meDto.employeeId());
        assertNull(meDto.employeeName());
    }
}
