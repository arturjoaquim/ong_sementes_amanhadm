package br.ong.sementesamanha.erp.modules.education.application.dtos.user;

import java.util.Set;

public record UpdateUserDTO(
    Boolean active,
    Set<Long> groupIds,
    Long employeeId,
    Boolean unlinkEmployee
) {}
