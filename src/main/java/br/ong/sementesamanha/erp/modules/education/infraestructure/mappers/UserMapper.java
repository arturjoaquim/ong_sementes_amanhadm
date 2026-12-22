package br.ong.sementesamanha.erp.modules.education.infraestructure.mappers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.user.AccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.PolicyDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class UserMapper {

    private final AccessGroupMapper accessGroupMapper;

    public UserMapper(AccessGroupMapper accessGroupMapper) {
        this.accessGroupMapper = accessGroupMapper;
    }

    public UserDTO toDTO(User entity) {
        return toDTO(entity, null);
    }

    public UserDTO toDTO(User entity, Employee linkedEmployee) {
        if (entity == null) return null;
        List<AccessGroupDTO> groups = entity.getGroups() != null
                ? entity.getGroups().stream().map(accessGroupMapper::toDTO).toList()
                : Collections.emptyList();

        List<String> policies = groups.stream()
                .flatMap(g -> g.policies() != null ? g.policies().stream() : java.util.stream.Stream.empty())
                .map(PolicyDTO::name)
                .distinct()
                .sorted()
                .toList();

        Long employeeId = linkedEmployee != null ? linkedEmployee.getId() : null;
        String employeeName = (linkedEmployee != null && linkedEmployee.getPerson() != null)
                ? linkedEmployee.getPerson().getPersonName()
                : null;

        return new UserDTO(
                entity.getId(),
                entity.getLogin(),
                entity.isActive(),
                groups,
                policies,
                employeeId,
                employeeName
        );
    }

    public User toEntity(UserDTO dto) {
        if (dto == null) return null;
        User entity = new User();
        entity.setId(dto.id());
        entity.setLogin(dto.username());
        entity.setActive(dto.active());
        return entity;
    }
}
