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
import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class PasswordManagementService {

    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurePasswordGenerator passwordGenerator;
    private final EmailService emailService;

    public PasswordManagementService(
            UserRepository userRepository,
            EmployeeRepository employeeRepository,
            PasswordEncoder passwordEncoder,
            SecurePasswordGenerator passwordGenerator,
            EmailService emailService) {
        this.userRepository = userRepository;
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.emailService = emailService;
    }

    @Transactional
    public void changePassword(String login, ChangePasswordDTO dto) {
        if (dto == null || isBlank(dto.currentPassword()) || isBlank(dto.newPassword())) {
            throw new IllegalArgumentException("Senha atual e nova senha são obrigatórias.");
        }

        User user = userRepository.findByLogin(login)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado: " + login));

        if (!passwordEncoder.matches(dto.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException("Senha atual incorreta.");
        }

        validatePasswordStrength(dto.newPassword());

        if (dto.newPassword().equals(dto.currentPassword())) {
            throw new BusinessException("A nova senha deve ser diferente da senha atual.");
        }

        user.setPasswordHash(passwordEncoder.encode(dto.newPassword()));
        userRepository.save(user);
    }

    @Transactional
    public void resetPasswordByAdmin(Long userId, String emailOverride) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com id: " + userId));

        if (!user.isActive()) {
            throw new BusinessException("Não é possível redefinir a senha de um usuário inativo.");
        }

        String recipientEmail = resolveRecipientEmail(user, emailOverride)
                .orElseThrow(() -> new BusinessException(
                        "Usuário não possui e-mail cadastrado. Informe um e-mail válido para enviar a nova senha."));

        String newRawPassword = passwordGenerator.generateDefault();
        user.setPasswordHash(passwordEncoder.encode(newRawPassword));
        if (isBlank(user.getEmail())) {
            user.setEmail(recipientEmail.toLowerCase());
        }
        userRepository.saveAndFlush(user);

        emailService.sendAdminResetPassword(recipientEmail, user.getLogin(), newRawPassword);
    }

    private Optional<String> resolveRecipientEmail(User user, String emailOverride) {
        if (!isBlank(emailOverride)) {
            String trimmed = emailOverride.trim();
            if (!trimmed.contains("@")) {
                throw new IllegalArgumentException("E-mail informado é inválido.");
            }
            return Optional.of(trimmed);
        }

        if (!isBlank(user.getEmail()) && user.getEmail().contains("@")) {
            return Optional.of(user.getEmail().trim());
        }

        return employeeRepository.findBySystemUserId(user.getId())
                .map(Employee::getPerson)
                .map(IndividualPerson::getBasePerson)
                .map(Person::getContact)
                .map(PersonContact::getEmail)
                .filter(email -> !isBlank(email) && email.contains("@"))
                .map(String::trim);
    }

    private static void validatePasswordStrength(String password) {
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new BusinessException("A nova senha deve ter no mínimo " + MIN_PASSWORD_LENGTH + " caracteres.");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            throw new BusinessException("A nova senha deve conter ao menos uma letra e um número.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
