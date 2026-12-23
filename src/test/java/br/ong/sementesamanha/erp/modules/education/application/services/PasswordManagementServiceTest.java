package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.ChangePasswordDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.IndividualPerson;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Person;
import br.ong.sementesamanha.erp.modules.education.domain.entities.PersonContact;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordManagementServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private EmailService emailService;

    private PasswordEncoder passwordEncoder;
    private SecurePasswordGenerator passwordGenerator;
    private PasswordManagementService service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        passwordGenerator = new SecurePasswordGenerator();
        service = new PasswordManagementService(
                userRepository,
                employeeRepository,
                passwordEncoder,
                passwordGenerator,
                emailService
        );
    }

    @Test
    void changePasswordShouldUpdateHashWhenCurrentPasswordMatches() {
        User user = activeUser(1L, "educador", "user@sementes.ong.br", "SenhaAntiga1");
        when(userRepository.findByLogin("educador")).thenReturn(Optional.of(user));

        service.changePassword("educador", new ChangePasswordDTO("SenhaAntiga1", "NovaSenha2"));

        assertTrue(passwordEncoder.matches("NovaSenha2", user.getPasswordHash()));
        assertFalse(passwordEncoder.matches("SenhaAntiga1", user.getPasswordHash()));
        verify(userRepository).save(user);
    }

    @Test
    void changePasswordShouldRejectIncorrectCurrentPasswordAndWeakOrSamePassword() {
        User user = activeUser(1L, "educador", "user@sementes.ong.br", "SenhaAntiga1");
        when(userRepository.findByLogin("educador")).thenReturn(Optional.of(user));

        assertThrows(
                BusinessException.class,
                () -> service.changePassword("educador", new ChangePasswordDTO("Errada123", "NovaSenha2"))
        );
        assertThrows(
                BusinessException.class,
                () -> service.changePassword("educador", new ChangePasswordDTO("SenhaAntiga1", "curta1"))
        );
        assertThrows(
                BusinessException.class,
                () -> service.changePassword("educador", new ChangePasswordDTO("SenhaAntiga1", "SenhaAntiga1"))
        );
        verify(userRepository, never()).save(any());
    }

    @Test
    void resetPasswordByAdminShouldGenerateRandomPasswordAndSendEmailViaUserOrEmployeeFallback() {
        User user = activeUser(7L, "ana", null, "SenhaInicial1");
        PersonContact contact = new PersonContact();
        contact.setEmail("ana@sementes.ong.br");
        Person person = new Person();
        person.setContact(contact);
        IndividualPerson individualPerson = new IndividualPerson();
        individualPerson.setBasePerson(person);
        Employee employee = new Employee();
        employee.setPerson(individualPerson);
        employee.setSystemUser(user);

        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(employeeRepository.findBySystemUserId(7L)).thenReturn(Optional.of(employee));

        service.resetPasswordByAdmin(7L, null);

        assertEquals("ana@sementes.ong.br", user.getEmail());
        assertFalse(passwordEncoder.matches("SenhaInicial1", user.getPasswordHash()));
        verify(userRepository).saveAndFlush(user);
        verify(emailService).sendAdminResetPassword(eq("ana@sementes.ong.br"), eq("ana"), anyString());
    }

    @Test
    void resetPasswordByAdminShouldRejectInactiveUserOrMissingEmail() {
        User inactive = activeUser(8L, "inativo", "inativo@sementes.ong.br", "Senha123");
        inactive.setActive(false);
        when(userRepository.findById(8L)).thenReturn(Optional.of(inactive));

        assertThrows(BusinessException.class, () -> service.resetPasswordByAdmin(8L, null));

        User noEmail = activeUser(9L, "sememail", null, "Senha123");
        when(userRepository.findById(9L)).thenReturn(Optional.of(noEmail));
        when(employeeRepository.findBySystemUserId(9L)).thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> service.resetPasswordByAdmin(9L, null));
        verify(emailService, never()).sendAdminResetPassword(any(), any(), any());
    }

    private User activeUser(Long id, String login, String email, String rawPassword) {
        User user = new User();
        user.setId(id);
        user.setLogin(login);
        user.setEmail(email);
        user.setActive(true);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        return user;
    }
}
