package br.ong.sementesamanha.erp.modules.education.application.dtos.student;

import br.ong.sementesamanha.erp.modules.education.application.dtos.guardian.CreateLegalGuardianDTO;

public record CreateStudentGuardianDTO(
    Long guardianId,
    CreateLegalGuardianDTO guardian,
    Long kinshipId
) {
    public CreateStudentGuardianDTO(Long guardianId, Long kinshipId) {
        this(guardianId, null, kinshipId);
    }
}
