package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.user.AccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.CreateAccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UpdateAccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.AccessGroup;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.AccessGroupMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.AccessGroupRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class AccessGroupService {

    private final AccessGroupRepository accessGroupRepository;
    private final UserRepository userRepository;
    private final AccessGroupMapper accessGroupMapper;

    public AccessGroupService(AccessGroupRepository accessGroupRepository,
                              UserRepository userRepository,
                              AccessGroupMapper accessGroupMapper) {
        this.accessGroupRepository = accessGroupRepository;
        this.userRepository = userRepository;
        this.accessGroupMapper = accessGroupMapper;
    }

    @Transactional(readOnly = true)
    public List<AccessGroupDTO> findAll() {
        return accessGroupRepository.findAll().stream()
                .map(accessGroupMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public AccessGroupDTO create(CreateAccessGroupDTO dto) {
        String normalizedName = normalizeRoleName(dto.name());
        if (accessGroupRepository.findByNameIgnoreCase(normalizedName).isPresent()) {
            throw new IllegalArgumentException("Já existe uma role com o nome: " + normalizedName);
        }

        AccessGroup group = new AccessGroup();
        group.setName(normalizedName);
        group.setDescription(dto.description() != null ? dto.description().trim() : "");

        return accessGroupMapper.toDTO(accessGroupRepository.save(group));
    }

    @Transactional
    public AccessGroupDTO update(Long id, UpdateAccessGroupDTO dto) {
        AccessGroup existing = accessGroupRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Role não encontrada com id: " + id));

        if (dto.name() != null && !dto.name().isBlank()) {
            String normalizedName = normalizeRoleName(dto.name());
            if ("ADMIN".equalsIgnoreCase(existing.getName()) && !"ADMIN".equalsIgnoreCase(normalizedName)) {
                throw new IllegalArgumentException("Não é possível renomear a role ADMIN.");
            }
            if (!normalizedName.equalsIgnoreCase(existing.getName())
                    && accessGroupRepository.findByNameIgnoreCase(normalizedName).isPresent()) {
                throw new IllegalArgumentException("Já existe uma role com o nome: " + normalizedName);
            }
            existing.setName(normalizedName);
        }

        if (dto.description() != null) {
            existing.setDescription(dto.description().trim());
        }

        return accessGroupMapper.toDTO(accessGroupRepository.save(existing));
    }

    @Transactional
    public void delete(Long id) {
        AccessGroup existing = accessGroupRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Role não encontrada com id: " + id));

        if ("ADMIN".equalsIgnoreCase(existing.getName())) {
            throw new IllegalArgumentException("Não é possível excluir a role ADMIN.");
        }

        if (userRepository.existsByGroupsId(id)) {
            throw new IllegalArgumentException("Não é possível excluir uma role que está atribuída a usuários.");
        }

        accessGroupRepository.delete(existing);
    }

    private String normalizeRoleName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            throw new IllegalArgumentException("Nome da role é obrigatório.");
        }
        return rawName.trim().replaceAll("\\s+", "_").toUpperCase();
    }
}
