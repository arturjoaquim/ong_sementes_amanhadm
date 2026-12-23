package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.CreateUserDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.MessageResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.AdminResetPasswordDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UpdateUserDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.application.services.PasswordManagementService;
import br.ong.sementesamanha.erp.modules.education.application.services.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/users")
@PreAuthorize("hasAnyRole('VISUALIZAR_USUARIOS', 'GERENCIAR_USUARIOS')")
public class UserController {

    private final UserService userService;
    private final PasswordManagementService passwordManagementService;

    public UserController(UserService userService, PasswordManagementService passwordManagementService) {
        this.userService = userService;
        this.passwordManagementService = passwordManagementService;
    }

    @GetMapping
    public ResponseEntity<PagedResponseDTO<UserDTO>> getAll(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(userService.findAll(search, PagedResponseDTO.toPageRequest(page, size)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.findById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('GERENCIAR_USUARIOS')")
    public ResponseEntity<UserDTO> create(@RequestBody CreateUserDTO dto) {
        UserDTO createdUser = userService.create(dto);
        return ResponseEntity.created(URI.create("/users/" + createdUser.id())).body(createdUser);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('GERENCIAR_USUARIOS')")
    public ResponseEntity<UserDTO> update(
            @PathVariable Long id,
            @RequestBody UpdateUserDTO dto,
            Authentication authentication) {
        String currentUsername = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(userService.update(id, dto, currentUsername));
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasRole('GERENCIAR_USUARIOS')")
    public ResponseEntity<MessageResponseDTO> resetPasswordByAdmin(
            @PathVariable Long id,
            @RequestBody(required = false) AdminResetPasswordDTO dto) {
        passwordManagementService.resetPasswordByAdmin(id, dto != null ? dto.email() : null);
        return ResponseEntity.ok(new MessageResponseDTO("Nova senha gerada e enviada por e-mail com sucesso."));
    }
}
