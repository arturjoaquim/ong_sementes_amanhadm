package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.AccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.AccessGroupMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.AccessGroupRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    public PagedResponseDTO<AccessGroupDTO> findAll(Pageable pageable) {
        Page<AccessGroupDTO> page = accessGroupRepository.findAll(pageable)
                .map(accessGroupMapper::toDTO);
        return PagedResponseDTO.from(page);
    }
}
