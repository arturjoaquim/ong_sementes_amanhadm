package br.ong.sementesamanha.erp.modules.education.infraestructure.repositories;

import br.ong.sementesamanha.erp.modules.education.domain.entities.StudentMedication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StudentMedicationRepository extends JpaRepository<StudentMedication, Long> {
    Page<StudentMedication> findByHealthRecordStudentIdOrderByCreatedAtDesc(Long studentId, Pageable pageable);
}
