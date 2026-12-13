package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.user.AccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.AccessGroupMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.AccessGroupRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class AccessGroupService {

    private final AccessGroupRepository accessGroupRepository;
    private final AccessGroupMapper accessGroupMapper;

    public AccessGroupService(AccessGroupRepository accessGroupRepository,
                              AccessGroupMapper accessGroupMapper) {
        this.accessGroupRepository = accessGroupRepository;
        this.accessGroupMapper = accessGroupMapper;
    }

    @Transactional(readOnly = true)
    public List<AccessGroupDTO> findAll() {
        return accessGroupRepository.findAll().stream()
                .map(accessGroupMapper::toDTO)
                .collect(Collectors.toList());
    }
}
