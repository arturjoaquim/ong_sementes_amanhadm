package br.ong.sementesamanha.erp.modules.education.application.dtos.auth;

public record ResetPasswordDTO(
        String token,
        String newPassword
) {}
