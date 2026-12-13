package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.user.AccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.CreateAccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UpdateAccessGroupDTO;
import br.ong.sementesamanha.erp.modules.education.application.services.AccessGroupService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/access-groups")
@PreAuthorize("hasRole('ADMIN')")
public class AccessGroupController {

    private final AccessGroupService accessGroupService;

    public AccessGroupController(AccessGroupService accessGroupService) {
        this.accessGroupService = accessGroupService;
    }

    @GetMapping
    public ResponseEntity<List<AccessGroupDTO>> getAll() {
        return ResponseEntity.ok(accessGroupService.findAll());
    }

    @PostMapping
    public ResponseEntity<AccessGroupDTO> create(@RequestBody CreateAccessGroupDTO dto) {
        AccessGroupDTO created = accessGroupService.create(dto);
        return ResponseEntity.created(URI.create("/access-groups/" + created.id())).body(created);
    }

    @PatchMapping("/{id}")
    public ResponseEntity<AccessGroupDTO> update(@PathVariable Long id, @RequestBody UpdateAccessGroupDTO dto) {
        return ResponseEntity.ok(accessGroupService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        accessGroupService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
