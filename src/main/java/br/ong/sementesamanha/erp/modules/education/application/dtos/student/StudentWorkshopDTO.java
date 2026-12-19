package br.ong.sementesamanha.erp.modules.education.application.dtos.student;

import java.time.LocalDateTime;

public record StudentWorkshopDTO(
    Long workshopId,
    String workshopName,
    Boolean active,
    LocalDateTime enrolledAt
) {}
