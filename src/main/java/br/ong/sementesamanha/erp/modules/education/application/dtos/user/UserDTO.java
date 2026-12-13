package br.ong.sementesamanha.erp.modules.education.application.dtos.user;

import java.util.List;

public record UserDTO (
        Long id,
        String username,
        String password,
        boolean active,
        List<AccessGroupDTO> accessGroups,
        Long employeeId,
        String employeeName
) {}
