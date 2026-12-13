package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.CreateUserDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UpdateUserDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.AccessGroup;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.UserMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.AccessGroupRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    public UserService(UserRepository userRepository,
                       AccessGroupRepository accessGroupRepository,
                       EmployeeRepository employeeRepository,
                       UserMapper userMapper,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.accessGroupRepository = accessGroupRepository;
        this.employeeRepository = employeeRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserDTO> findAll() {
        Map<Long, Employee> employeeByUserId = employeeRepository.findAll().stream()
                .filter(emp -> emp.getSystemUser() != null)
                .collect(Collectors.toMap(
                        emp -> emp.getSystemUser().getId(),
                        Function.identity(),
                        (existing, replacement) -> existing
                ));

        return userRepository.findAll().stream()
                .map(user -> userMapper.toDTO(user, employeeByUserId.get(user.getId())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public UserDTO findById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado com id: " + id));
        Employee employee = employeeRepository.findBySystemUserId(id).orElse(null);
        return userMapper.toDTO(user, employee);
    }

    @Transactional
    public UserDTO create(CreateUserDTO dto) {
        if (dto.login() == null || dto.login().isBlank()) {
            throw new IllegalArgumentException("Login é obrigatório.");
        }
        if (dto.password() == null || dto.password().isBlank()) {
            throw new IllegalArgumentException("Senha é obrigatória.");
        }
        if (userRepository.findByLogin(dto.login().trim()).isPresent()) {
            throw new IllegalArgumentException("Login já está em uso.");
        }

        User user = new User();
        user.setLogin(dto.login().trim());
        user.setPasswordHash(passwordEncoder.encode(dto.password()));
        user.setActive(true);

        if (dto.groupIds() != null && !dto.groupIds().isEmpty()) {
            Set<AccessGroup> groups = new HashSet<>(accessGroupRepository.findAllById(dto.groupIds()));
            user.setGroups(groups);
        } else {
            user.setGroups(new HashSet<>());
        }

        User savedUser = userRepository.save(user);

        Employee linkedEmployee = null;
        if (dto.employeeId() != null) {
            linkedEmployee = employeeRepository.findById(dto.employeeId())
                    .orElseThrow(() -> new IllegalArgumentException("Funcionário não encontrado com id: " + dto.employeeId()));
            linkedEmployee.setSystemUser(savedUser);
            employeeRepository.save(linkedEmployee);
        }

        return userMapper.toDTO(savedUser, linkedEmployee);
    }

    @Transactional
    public UserDTO update(Long id, UpdateUserDTO dto, String currentUsername) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado com id: " + id));

        boolean isSelf = currentUsername != null && currentUsername.equalsIgnoreCase(user.getLogin());

        if (dto.login() != null && !dto.login().isBlank() && !dto.login().trim().equals(user.getLogin())) {
            if (userRepository.findByLogin(dto.login().trim()).isPresent()) {
                throw new IllegalArgumentException("Login já está em uso.");
            }
            user.setLogin(dto.login().trim());
        }

        if (dto.password() != null && !dto.password().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(dto.password()));
        }

        if (dto.active() != null) {
            if (isSelf && !dto.active()) {
                throw new IllegalArgumentException("Não é possível desativar a própria conta de administrador.");
            }
            user.setActive(dto.active());
        }

        if (dto.groupIds() != null) {
            Set<AccessGroup> newGroups = new HashSet<>(accessGroupRepository.findAllById(dto.groupIds()));
            if (isSelf) {
                boolean keepsAdmin = newGroups.stream()
                        .anyMatch(g -> "ADMIN".equalsIgnoreCase(g.getName()));
                if (!keepsAdmin) {
                    throw new IllegalArgumentException("Não é possível remover a própria role ADMIN.");
                }
            }
            user.setGroups(newGroups);
        }

        User savedUser = userRepository.save(user);

        Employee currentLinked = employeeRepository.findBySystemUserId(id).orElse(null);

        if (Boolean.TRUE.equals(dto.unlinkEmployee())) {
            if (currentLinked != null) {
                currentLinked.setSystemUser(null);
                employeeRepository.save(currentLinked);
                currentLinked = null;
            }
        } else if (dto.employeeId() != null) {
            if (currentLinked != null && !currentLinked.getId().equals(dto.employeeId())) {
                currentLinked.setSystemUser(null);
                employeeRepository.save(currentLinked);
            }
            Employee newLinked = employeeRepository.findById(dto.employeeId())
                    .orElseThrow(() -> new IllegalArgumentException("Funcionário não encontrado com id: " + dto.employeeId()));
            newLinked.setSystemUser(savedUser);
            currentLinked = employeeRepository.save(newLinked);
        }

        return userMapper.toDTO(savedUser, currentLinked);
    }
}
