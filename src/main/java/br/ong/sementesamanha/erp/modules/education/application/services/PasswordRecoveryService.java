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
import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class PasswordRecoveryService {

    private static final Logger log = LoggerFactory.getLogger(PasswordRecoveryService.class);
    private static final int TOKEN_BYTES = 32;
    private static final int MIN_PASSWORD_LENGTH = 8;

    public static final String GENERIC_RECOVERY_MESSAGE =
            "Se existir uma conta ativa com os dados informados, enviaremos as instruções para redefinição de senha.";

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final String frontendBaseUrl;
    private final int tokenExpirationMinutes;
    private final SecureRandom secureRandom = new SecureRandom();

    public PasswordRecoveryService(
            UserRepository userRepository,
            EmployeeRepository employeeRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            @Value("${app.frontend.url:http://localhost:4200}") String frontendBaseUrl,
            @Value("${app.auth.recovery.token-expiration-minutes:30}") int tokenExpirationMinutes) {
        this.userRepository = userRepository;
        this.employeeRepository = employeeRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.frontendBaseUrl = normalizeBaseUrl(frontendBaseUrl);
        this.tokenExpirationMinutes = Math.max(5, tokenExpirationMinutes);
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
    public String requestPasswordReset(ForgotPasswordDTO dto) {
        if (dto == null || isBlank(dto.loginOrEmail())) {
            throw new IllegalArgumentException("Informe o login ou e-mail.");
        }

        String input = dto.loginOrEmail().trim();
        Optional<User> userOpt = findUserByLoginOrEmail(input);

        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (user.isActive()) {
                resolveUserEmail(user).ifPresent(email -> issueAndSendResetToken(user, email));
            }
        }

        return GENERIC_RECOVERY_MESSAGE;
    }

    @Transactional
    public void resetPassword(ResetPasswordDTO dto) {
        if (dto == null || isBlank(dto.token()) || isBlank(dto.newPassword())) {
            throw new IllegalArgumentException("Token e nova senha são obrigatórios.");
        }

        validatePasswordStrength(dto.newPassword());

        String tokenHash = sha256Hex(dto.token().trim());
        PasswordResetToken resetToken = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException("Token de redefinição inválido ou expirado."));

        LocalDateTime now = LocalDateTime.now();
        if (resetToken.getUsedAt() != null || resetToken.getExpiresAt().isBefore(now)) {
            throw new BusinessException("Token de redefinição inválido ou expirado.");
        }

        User user = resetToken.getUser();
        if (!user.isActive()) {
            throw new BusinessException("Usuário inativo.");
        }

        user.setPasswordHash(passwordEncoder.encode(dto.newPassword()));
        userRepository.save(user);

        resetToken.setUsedAt(now);
        tokenRepository.save(resetToken);
        tokenRepository.invalidateActiveTokensByUserId(user.getId(), now);
    }

    private Optional<User> findUserByLoginOrEmail(String input) {
        Optional<User> byLogin = userRepository.findByLoginIgnoreCase(input);
        if (byLogin.isPresent()) {
            return byLogin;
        }
        Optional<User> byEmail = userRepository.findByEmailIgnoreCase(input);
        if (byEmail.isPresent()) {
            return byEmail;
        }
        return employeeRepository.findByPersonBasePersonContactEmailIgnoreCaseAndSystemUserIsNotNull(input)
                .map(Employee::getSystemUser);
    }

    private Optional<String> resolveUserEmail(User user) {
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

    private void issueAndSendResetToken(User user, String recipientEmail) {
        LocalDateTime now = LocalDateTime.now();
        tokenRepository.invalidateActiveTokensByUserId(user.getId(), now);

        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        PasswordResetToken entity = new PasswordResetToken();
        entity.setUser(user);
        entity.setTokenHash(sha256Hex(rawToken));
        entity.setCreatedAt(now);
        entity.setExpiresAt(now.plusMinutes(tokenExpirationMinutes));
        tokenRepository.save(entity);

        String resetUrl = frontendBaseUrl + "/reset-password?token=" + rawToken;
        try {
            emailService.sendPasswordResetLink(recipientEmail, user.getLogin(), resetUrl, tokenExpirationMinutes);
        } catch (RuntimeException ex) {
            log.error("Falha ao enviar e-mail de recuperação de senha para o usuário '{}': {}", user.getLogin(), ex.getMessage());
        }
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

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Algoritmo SHA-256 indisponível.", ex);
        }
    }

    private static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "http://localhost:4200";
        }
        String trimmed = baseUrl.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
