package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.ChangePasswordDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.ForgotPasswordDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.LoginDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.MessageResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.auth.ResetPasswordDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.application.services.AuthService;
import br.ong.sementesamanha.erp.modules.education.application.services.PasswordRecoveryService;
import br.ong.sementesamanha.erp.modules.education.application.services.RecoveryRateLimiter;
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
    private final PasswordRecoveryService passwordRecoveryService;
    private final RecoveryRateLimiter recoveryRateLimiter;

    public AuthController(
            AuthService authService,
            PasswordRecoveryService passwordRecoveryService,
            RecoveryRateLimiter recoveryRateLimiter) {
        this.authService = authService;
        this.passwordRecoveryService = passwordRecoveryService;
        this.recoveryRateLimiter = recoveryRateLimiter;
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
        passwordRecoveryService.changePassword(authentication.getName(), dto);
        return ResponseEntity.ok(new MessageResponseDTO("Senha alterada com sucesso."));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponseDTO> forgotPassword(
            @RequestBody ForgotPasswordDTO dto,
            HttpServletRequest request) {
        recoveryRateLimiter.checkAllowed("forgot:" + extractClientIp(request));
        String message = passwordRecoveryService.requestPasswordReset(dto);
        return ResponseEntity.ok(new MessageResponseDTO(message));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponseDTO> resetPassword(
            @RequestBody ResetPasswordDTO dto,
            HttpServletRequest request) {
        recoveryRateLimiter.checkAllowed("reset:" + extractClientIp(request));
        passwordRecoveryService.resetPassword(dto);
        return ResponseEntity.ok(new MessageResponseDTO("Senha redefinida com sucesso."));
    }

    private static String extractClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
