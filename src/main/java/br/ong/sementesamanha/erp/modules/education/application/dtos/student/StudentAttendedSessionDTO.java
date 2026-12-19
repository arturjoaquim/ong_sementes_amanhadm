package br.ong.sementesamanha.erp.modules.education.application.dtos.student;

import java.time.LocalDateTime;

public record StudentAttendedSessionDTO(
    Long sessionId,
    Long workshopId,
    String workshopName,
    String description,
    String responsibleEducatorName,
    LocalDateTime sessionDate
) {}
