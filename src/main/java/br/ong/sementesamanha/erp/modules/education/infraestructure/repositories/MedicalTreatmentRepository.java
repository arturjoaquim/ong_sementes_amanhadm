package br.ong.sementesamanha.erp.modules.education.infraestructure.repositories;

import br.ong.sementesamanha.erp.modules.education.domain.entities.MedicalTreatment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MedicalTreatmentRepository extends JpaRepository<MedicalTreatment, Long> {
    Page<MedicalTreatment> findByHealthRecordStudentIdOrderByCreatedAtDesc(Long studentId, Pageable pageable);
}
