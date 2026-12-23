package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.ChangePasswordDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.LoginDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.MessageResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.application.services.AuthService;
import br.ong.sementesamanha.erp.modules.education.application.services.PasswordManagementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final PasswordManagementService passwordManagementService;

    public AuthController(
            AuthService authService,
            PasswordManagementService passwordManagementService) {
        this.authService = authService;
        this.passwordManagementService = passwordManagementService;
    }

    @PostMapping("/login")
    public ResponseEntity<UserDTO> login(@RequestBody LoginDTO dto, HttpServletRequest request, HttpServletResponse response) {
        UserDTO user = authService.login(dto, request, response);
        return ResponseEntity.ok(user);
    }

    @GetMapping("/me")
    public ResponseEntity<UserDTO> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(authService.getCurrentUser(authentication.getName()));
    }

    @PostMapping("/change-password")
    public ResponseEntity<MessageResponseDTO> changePassword(
            @RequestBody ChangePasswordDTO dto,
            Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(401).build();
        }
        passwordManagementService.changePassword(authentication.getName(), dto);
        return ResponseEntity.ok(new MessageResponseDTO("Senha alterada com sucesso."));
    }
}
