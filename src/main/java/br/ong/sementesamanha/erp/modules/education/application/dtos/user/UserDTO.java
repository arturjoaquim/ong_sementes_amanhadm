package br.ong.sementesamanha.erp.modules.education.application.dtos.user;

import java.util.Collections;
import java.util.List;

public record UserDTO(
        Long id,
        String username,
        boolean active,
        List<AccessGroupDTO> accessGroups,
        List<String> policies,
        Long employeeId,
        String employeeName
) {
    public UserDTO(Long id, String username, boolean active, List<AccessGroupDTO> accessGroups) {
        this(id, username, active, accessGroups, Collections.emptyList(), null, null);
    }

    public UserDTO(Long id, String username, boolean active, List<AccessGroupDTO> accessGroups, List<String> policies) {
        this(id, username, active, accessGroups, policies, null, null);
    }
}
