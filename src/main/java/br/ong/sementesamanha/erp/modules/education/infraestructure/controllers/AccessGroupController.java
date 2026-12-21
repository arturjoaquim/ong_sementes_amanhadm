package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.AccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.application.services.AccessGroupService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/access-groups")
@PreAuthorize("hasAnyRole('VISUALIZAR_USUARIOS', 'GERENCIAR_USUARIOS')")
public class AccessGroupController {

    private final AccessGroupService accessGroupService;

    public AccessGroupController(AccessGroupService accessGroupService) {
        this.accessGroupService = accessGroupService;
    }

    @GetMapping
    public ResponseEntity<PagedResponseDTO<AccessGroupDTO>> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(accessGroupService.findAll(PagedResponseDTO.toPageRequest(page, size)));
    }
}
