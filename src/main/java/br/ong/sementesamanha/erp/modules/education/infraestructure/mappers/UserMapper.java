package br.ong.sementesamanha.erp.modules.education.infraestructure.mappers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.stream.Collectors;

@Component
public class UserMapper {

    private final AccessGroupMapper accessGroupMapper;

    public UserMapper(AccessGroupMapper accessGroupMapper) {
        this.accessGroupMapper = accessGroupMapper;
    }

    public UserDTO toDTO(User entity) {
        if (entity == null) return null;
        return new UserDTO(
                entity.getId(),
                entity.getLogin(),
                entity.isActive(),
                entity.getGroups() != null ? entity.getGroups().stream()
                        .map(accessGroupMapper::toDTO)
                        .collect(Collectors.toList()) : Collections.emptyList()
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
