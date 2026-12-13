package br.ong.sementesamanha.erp.modules.education.infraestructure.config;

import br.ong.sementesamanha.erp.modules.education.application.services.EmailService;
import br.ong.sementesamanha.erp.modules.education.application.services.SecurePasswordGenerator;
import br.ong.sementesamanha.erp.modules.education.domain.entities.AccessGroup;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.AccessGroupRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final AccessGroupRepository accessGroupRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurePasswordGenerator passwordGenerator;
    private final EmailService emailService;
    private final String bootstrapLogin;
    private final String bootstrapEmail;

    public AdminBootstrapRunner(UserRepository userRepository,
                                AccessGroupRepository accessGroupRepository,
                                PasswordEncoder passwordEncoder,
                                SecurePasswordGenerator passwordGenerator,
                                EmailService emailService,
                                @Value("${app.admin.bootstrap.login:}") String bootstrapLogin,
                                @Value("${app.admin.bootstrap.email:}") String bootstrapEmail) {
        this.userRepository = userRepository;
        this.accessGroupRepository = accessGroupRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.emailService = emailService;
        this.bootstrapLogin = bootstrapLogin;
        this.bootstrapEmail = bootstrapEmail;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (bootstrapLogin == null || bootstrapLogin.isBlank() || bootstrapEmail == null || bootstrapEmail.isBlank()) {
            return;
        }

        boolean hasActiveAdmin = userRepository.findAll().stream()
                .anyMatch(u -> u.isActive() && u.getGroups() != null &&
                        u.getGroups().stream().anyMatch(g -> "ADMIN".equalsIgnoreCase(g.getName())));

        if (hasActiveAdmin) {
            return;
        }

        AccessGroup adminGroup = accessGroupRepository.findByNameIgnoreCase("ADMIN")
                .orElseGet(() -> {
                    AccessGroup group = new AccessGroup();
                    group.setName("ADMIN");
                    group.setDescription("Administrador do sistema");
                    group.setCreatedBy(1L);
                    return accessGroupRepository.saveAndFlush(group);
                });

        String normalizedLogin = bootstrapLogin.trim();
        if (userRepository.findByLogin(normalizedLogin).isPresent()) {
            return;
        }

        String rawPassword = passwordGenerator.generateDefault();

        User admin = new User();
        admin.setLogin(normalizedLogin);
        admin.setPasswordHash(passwordEncoder.encode(rawPassword));
        admin.setActive(true);
        admin.setCreatedBy(1L);
        admin.assignGroups(Set.of(adminGroup), 1L);
        userRepository.saveAndFlush(admin);

        emailService.sendUserCredentials(bootstrapEmail.trim(), normalizedLogin, rawPassword);
        log.info("Administrador inicial '{}' provisionado e credenciais enviadas por e-mail.", normalizedLogin);
    }
}
