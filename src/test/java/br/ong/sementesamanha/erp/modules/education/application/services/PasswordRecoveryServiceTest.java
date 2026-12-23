package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.ChangePasswordDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.ForgotPasswordDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.ResetPasswordDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.IndividualPerson;
import br.ong.sementesamanha.erp.modules.education.domain.entities.PasswordResetToken;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Person;
import br.ong.sementesamanha.erp.modules.education.domain.entities.PersonContact;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.PasswordResetTokenRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordRecoveryServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private PasswordResetTokenRepository tokenRepository;
    @Mock
    private EmailService emailService;

    private PasswordEncoder passwordEncoder;
    private PasswordRecoveryService service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        service = new PasswordRecoveryService(
                userRepository,
                employeeRepository,
                tokenRepository,
                passwordEncoder,
                emailService,
                "https://app.sementes.ong.br/",
                30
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
    void changePasswordShouldRejectIncorrectCurrentPassword() {
        User user = activeUser(1L, "educador", "user@sementes.ong.br", "SenhaAntiga1");
        when(userRepository.findByLogin("educador")).thenReturn(Optional.of(user));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.changePassword("educador", new ChangePasswordDTO("Errada123", "NovaSenha2"))
        );

        assertEquals("Senha atual incorreta.", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void changePasswordShouldRejectWeakOrSamePassword() {
        User user = activeUser(1L, "educador", "user@sementes.ong.br", "SenhaAntiga1");
        when(userRepository.findByLogin("educador")).thenReturn(Optional.of(user));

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
    void requestPasswordResetShouldReturnIdenticalMessageWhenUserDoesNotExist() {
        when(userRepository.findByLoginIgnoreCase("naoexiste")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("naoexiste")).thenReturn(Optional.empty());
        when(employeeRepository.findByPersonBasePersonContactEmailIgnoreCaseAndSystemUserIsNotNull("naoexiste"))
                .thenReturn(Optional.empty());

        String response = service.requestPasswordReset(new ForgotPasswordDTO("naoexiste"));

        assertEquals(PasswordRecoveryService.GENERIC_RECOVERY_MESSAGE, response);
        verify(tokenRepository, never()).save(any());
        verify(emailService, never()).sendPasswordResetLink(any(), any(), any(), anyInt());
    }

    @Test
    void requestPasswordResetShouldStoreHashedTokenAndSendLinkViaEmployeeContactFallback() {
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

        when(userRepository.findByLoginIgnoreCase("ana")).thenReturn(Optional.of(user));
        when(employeeRepository.findBySystemUserId(7L)).thenReturn(Optional.of(employee));

        String response = service.requestPasswordReset(new ForgotPasswordDTO("ana"));

        assertEquals(PasswordRecoveryService.GENERIC_RECOVERY_MESSAGE, response);

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).invalidateActiveTokensByUserId(eq(7L), any(LocalDateTime.class));
        verify(tokenRepository).save(tokenCaptor.capture());

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetLink(eq("ana@sementes.ong.br"), eq("ana"), urlCaptor.capture(), eq(30));

        String resetUrl = urlCaptor.getValue();
        assertTrue(resetUrl.startsWith("https://app.sementes.ong.br/reset-password?token="));
        String rawToken = resetUrl.substring(resetUrl.indexOf("token=") + 6);
        assertEquals(PasswordRecoveryService.sha256Hex(rawToken), tokenCaptor.getValue().getTokenHash());
        assertNotEquals(rawToken, tokenCaptor.getValue().getTokenHash());
    }

    @Test
    void resetPasswordShouldUpdatePasswordAndMarkTokenUsed() {
        User user = activeUser(3L, "carlos", "carlos@sementes.ong.br", "Antiga123");
        String rawToken = "token-valido-123";
        PasswordResetToken stored = new PasswordResetToken();
        stored.setUser(user);
        stored.setTokenHash(PasswordRecoveryService.sha256Hex(rawToken));
        stored.setCreatedAt(LocalDateTime.now().minusMinutes(5));
        stored.setExpiresAt(LocalDateTime.now().plusMinutes(25));

        when(tokenRepository.findByTokenHash(PasswordRecoveryService.sha256Hex(rawToken)))
                .thenReturn(Optional.of(stored));

        service.resetPassword(new ResetPasswordDTO(rawToken, "NovaSenha99"));

        assertTrue(passwordEncoder.matches("NovaSenha99", user.getPasswordHash()));
        assertNotNull(stored.getUsedAt());
        verify(userRepository).save(user);
        verify(tokenRepository).save(stored);
    }

    @Test
    void resetPasswordShouldRejectExpiredOrReusedToken() {
        User user = activeUser(3L, "carlos", "carlos@sementes.ong.br", "Antiga123");

        PasswordResetToken expired = new PasswordResetToken();
        expired.setUser(user);
        expired.setTokenHash(PasswordRecoveryService.sha256Hex("expirado"));
        expired.setCreatedAt(LocalDateTime.now().minusHours(2));
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(tokenRepository.findByTokenHash(PasswordRecoveryService.sha256Hex("expirado")))
                .thenReturn(Optional.of(expired));

        assertThrows(
                BusinessException.class,
                () -> service.resetPassword(new ResetPasswordDTO("expirado", "NovaSenha99"))
        );

        PasswordResetToken reused = new PasswordResetToken();
        reused.setUser(user);
        reused.setTokenHash(PasswordRecoveryService.sha256Hex("usado"));
        reused.setCreatedAt(LocalDateTime.now().minusMinutes(10));
        reused.setExpiresAt(LocalDateTime.now().plusMinutes(20));
        reused.setUsedAt(LocalDateTime.now().minusMinutes(2));
        when(tokenRepository.findByTokenHash(PasswordRecoveryService.sha256Hex("usado")))
                .thenReturn(Optional.of(reused));

        assertThrows(
                BusinessException.class,
                () -> service.resetPassword(new ResetPasswordDTO("usado", "NovaSenha99"))
        );
        verify(userRepository, never()).save(any());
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
