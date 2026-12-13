package br.ong.sementesamanha.erp.modules.education.application.dtos;

import java.util.Set;

public record CreateUserDTO(
    String login,
    String email,
    Set<Long> groupIds,
    Long employeeId
) {}
