package br.ong.sementesamanha.erp.modules.education.application.dtos.user;

import java.util.Collections;
import java.util.List;

public record AccessGroupDTO(
        Long id,
        String name,
        String description,
        List<PolicyDTO> policies
) {
    public AccessGroupDTO(Long id, String name, String description) {
        this(id, name, description, Collections.emptyList());
    }
}
