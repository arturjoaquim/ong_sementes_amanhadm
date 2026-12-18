package br.ong.sementesamanha.erp.modules.education.application.dtos.workshop;

import java.util.List;

public record UpdateWorkshopSessionDTO(
    String description,
    List<Long> studentIds
) {}
