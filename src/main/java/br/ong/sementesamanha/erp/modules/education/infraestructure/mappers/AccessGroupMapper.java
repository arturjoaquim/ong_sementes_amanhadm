package br.ong.sementesamanha.erp.modules.education.infraestructure.mappers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.user.AccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.PolicyDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.AccessGroup;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Policy;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;

@Component
public class AccessGroupMapper {

    public AccessGroupDTO toDTO(AccessGroup entity) {
        if (entity == null) return null;
        List<PolicyDTO> policies = entity.getPolicies() == null
                ? Collections.emptyList()
                : entity.getPolicies().stream()
                        .sorted(Comparator.comparing(Policy::getName))
                        .map(p -> new PolicyDTO(p.getId(), p.getName(), p.getDescription()))
                        .toList();

        return new AccessGroupDTO(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                policies
        );
    }

    public AccessGroup toEntity(AccessGroupDTO dto) {
        if (dto == null) return null;
        AccessGroup entity = new AccessGroup();
        entity.setId(dto.id());
        entity.setName(dto.name());
        entity.setDescription(dto.description());
        return entity;
    }
}
