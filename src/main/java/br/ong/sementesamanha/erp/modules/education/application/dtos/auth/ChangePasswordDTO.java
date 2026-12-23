package br.ong.sementesamanha.erp.modules.education.application.dtos.auth;

public record ChangePasswordDTO(
        String currentPassword,
        String newPassword
) {}
