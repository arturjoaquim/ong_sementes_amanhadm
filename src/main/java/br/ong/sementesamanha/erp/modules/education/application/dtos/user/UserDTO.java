package br.ong.sementesamanha.erp.modules.education.application.dtos.user;

import java.util.Collections;
import java.util.List;

public record UserDTO(
        Long id,
        String username,
        boolean active,
        List<AccessGroupDTO> accessGroups,
        List<String> policies
) {
    public UserDTO(Long id, String username, boolean active, List<AccessGroupDTO> accessGroups) {
        this(id, username, active, accessGroups, Collections.emptyList());
    }
}
