package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import br.ong.sementesamanha.erp.shared.exceptions.ConflictException;
import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;

import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.employee.CreateEmployeeDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.employee.EmployeePreviewResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.employee.UpdateEmployeeDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.IndividualPerson;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.enums.LookupTypeEnum;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.EmployeeMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.IndividualPersonMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.specifications.EmployeeSpecification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final IndividualPersonService personService;
    private final IndividualPersonMapper personMapper;
    private final UserRepository userRepository;
    private final LookupService lookupService;
    private final EmployeeMapper employeeMapper;

    public EmployeeService(EmployeeRepository employeeRepository,
                           IndividualPersonService personService,
                           IndividualPersonMapper personMapper,
                           UserRepository userRepository,
                           LookupService lookupService,
                           EmployeeMapper employeeMapper) {
        this.employeeRepository = employeeRepository;
        this.personService = personService;
        this.personMapper = personMapper;
        this.userRepository = userRepository;
        this.lookupService = lookupService;
        this.employeeMapper = employeeMapper;
    }

    @Transactional(readOnly = true)
    public Employee findByUserId(Long userId) {
        return employeeRepository.findBySystemUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Funcionário não encontrado para o usuário de id: " + userId));
    }

    @Transactional(readOnly = true)
    public Employee findById(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Funcionário não encontrado com o id: " + id));
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<EmployeePreviewResponseDTO> getAllPreviews(Pageable pageable) {
        return getAllPreviews(null, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<EmployeePreviewResponseDTO> getAllPreviews(String search, Pageable pageable) {
        Page<Employee> resultPage = (search != null && search.trim().length() >= GlobalSearchService.MIN_QUERY_LENGTH)
                ? employeeRepository.findAll(EmployeeSpecification.withSearch(search), pageable)
                : employeeRepository.findAll(pageable);
        return PagedResponseDTO.from(resultPage.map(employeeMapper::toPreview));
    }

    @Transactional
    public Employee create(CreateEmployeeDTO dto) {
        if (lookupService.getLookupAsMap(LookupTypeEnum.POSITION).get(dto.positionId()) == null) {
            throw new ResourceNotFoundException("Cargo não encontrado com o id: " + dto.positionId());
        }
        
        if (dto.systemUserId() == null) {
            throw new BusinessException("É obrigatório vincular um usuário do sistema ao funcionário.");
        }

        validateUniqueSystemUserLink(dto.systemUserId(), null);

        User systemUser = userRepository.findById(dto.systemUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Usuário do sistema não encontrado com o id: " + dto.systemUserId()));

        IndividualPerson person = personMapper.toDomain(dto.person());
        IndividualPerson savedPerson = personService.create(person);

        Employee employee = new Employee();
        employee.setPerson(savedPerson);
        employee.setPositionId(dto.positionId());
        employee.setSystemUser(systemUser);

        return employeeRepository.save(employee);
    }

    @Transactional
    public Employee update(Long id, UpdateEmployeeDTO dto) {
        Employee existingEmployee = employeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Funcionário não encontrado com o id: " + id));

        if (dto.positionId() != null) {
            if (lookupService.getLookupAsMap(LookupTypeEnum.POSITION).get(dto.positionId()) == null) {
                throw new ResourceNotFoundException("Cargo não encontrado com o id: " + dto.positionId());
            }
            existingEmployee.setPositionId(dto.positionId());
        }

        if (dto.systemUserId() != null) {
            validateUniqueSystemUserLink(dto.systemUserId(), id);
            User user = userRepository.findById(dto.systemUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Usuário do sistema não encontrado com o id: " + dto.systemUserId()));
            existingEmployee.setSystemUser(user);
        }

        if (dto.person() != null && existingEmployee.getPerson() != null) {
            personService.update(existingEmployee.getPerson().getId(), dto.person());
        }

        return employeeRepository.save(existingEmployee);
    }

    private void validateUniqueSystemUserLink(Long systemUserId, Long currentEmployeeId) {
        employeeRepository.findBySystemUserId(systemUserId)
                .filter(existing -> !existing.getId().equals(currentEmployeeId))
                .ifPresent(existing -> {
                    throw new ConflictException("Este usuário do sistema já está vinculado a outro funcionário.");
                });
    }

    @Transactional
    public void delete(Long id) {
        if (!employeeRepository.existsById(id)) {
            throw new ResourceNotFoundException("Funcionário não encontrado com o id: " + id);
        }
        employeeRepository.deleteById(id);
    }
}
