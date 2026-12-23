package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import br.ong.sementesamanha.erp.shared.exceptions.ConflictException;
import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;

import br.ong.sementesamanha.erp.modules.education.application.dtos.CreateUserDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UpdateUserDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.AccessGroup;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.UserMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.AccessGroupRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.specifications.UserSpecification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final AccessGroupRepository accessGroupRepository;
    private final EmployeeRepository employeeRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final SecurePasswordGenerator passwordGenerator;
    private final EmailService emailService;

    public UserService(UserRepository userRepository,
                       AccessGroupRepository accessGroupRepository,
                       EmployeeRepository employeeRepository,
                       UserMapper userMapper,
                       PasswordEncoder passwordEncoder,
                       SecurePasswordGenerator passwordGenerator,
                       EmailService emailService) {
        this.userRepository = userRepository;
        this.accessGroupRepository = accessGroupRepository;
        this.employeeRepository = employeeRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.emailService = emailService;
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<UserDTO> findAll(Pageable pageable) {
        return findAll(null, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<UserDTO> findAll(String search, Pageable pageable) {
        Page<User> usersPage = (search != null && search.trim().length() >= GlobalSearchService.MIN_QUERY_LENGTH)
                ? userRepository.findAll(UserSpecification.withSearch(search), pageable)
                : userRepository.findAll(pageable);
        List<Long> userIds = usersPage.getContent().stream()
                .map(User::getId)
                .toList();

        Map<Long, Employee> employeeByUserId = userIds.isEmpty()
                ? Collections.emptyMap()
                : employeeRepository.findAllBySystemUserIdIn(userIds).stream()
                        .filter(e -> e.getSystemUser() != null)
                        .collect(Collectors.toMap(
                                e -> e.getSystemUser().getId(),
                                Function.identity(),
                                (first, second) -> first
                        ));

        Page<UserDTO> page = usersPage.map(user -> userMapper.toDTO(user, employeeByUserId.get(user.getId())));
        return PagedResponseDTO.from(page);
    }

    @Transactional(readOnly = true)
    public UserDTO findById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com id: " + id));
        Employee linkedEmployee = employeeRepository.findBySystemUserId(id).orElse(null);
        return userMapper.toDTO(user, linkedEmployee);
    }

    @Transactional
    public UserDTO create(CreateUserDTO dto) {
        if (dto.login() == null || dto.login().isBlank()) {
            throw new IllegalArgumentException("Login é obrigatório.");
        }
        if (dto.email() == null || dto.email().isBlank() || !dto.email().contains("@")) {
            throw new IllegalArgumentException("E-mail válido é obrigatório para envio da senha inicial.");
        }
        String normalizedLogin = dto.login().trim();
        if (userRepository.findByLogin(normalizedLogin).isPresent()) {
            throw new ConflictException("Login já está em uso.");
        }

        String generatedPassword = passwordGenerator.generateDefault();

        User user = new User();
        user.setLogin(normalizedLogin);
        user.setEmail(dto.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(generatedPassword));
        user.setActive(true);

        if (dto.groupIds() != null && !dto.groupIds().isEmpty()) {
            Set<AccessGroup> groups = new HashSet<>(accessGroupRepository.findAllById(dto.groupIds()));
            user.setGroups(groups);
        } else {
            user.setGroups(new HashSet<>());
        }

        User savedUser = userRepository.saveAndFlush(user);

        // Envia a senha gerada diretamente para o e-mail do usuário apenas após flush bem-sucedido
        emailService.sendUserCredentials(dto.email().trim(), normalizedLogin, generatedPassword);

        return userMapper.toDTO(savedUser);
    }

    @Transactional
    public UserDTO update(Long id, UpdateUserDTO dto, String currentUsername) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com id: " + id));

        boolean isSelf = currentUsername != null && currentUsername.equalsIgnoreCase(user.getLogin());

        // Por política de segurança e auditoria, login e senha são imutáveis por administradores.
        if (dto.active() != null) {
            if (isSelf && !dto.active()) {
                throw new BusinessException("Não é possível desativar a própria conta de administrador.");
            }
            user.setActive(dto.active());
        }

        if (dto.groupIds() != null) {
            Set<AccessGroup> newGroups = new HashSet<>(accessGroupRepository.findAllById(dto.groupIds()));
            if (isSelf) {
                boolean keepsAdmin = newGroups.stream()
                        .anyMatch(g -> "ADMIN".equalsIgnoreCase(g.getName()));
                if (!keepsAdmin) {
                    throw new BusinessException("Não é possível remover a própria role ADMIN.");
                }
            }
            user.setGroups(newGroups);
        }

        User savedUser = userRepository.save(user);
        Employee linkedEmployee = employeeRepository.findBySystemUserId(id).orElse(null);
        return userMapper.toDTO(savedUser, linkedEmployee);
    }
}
