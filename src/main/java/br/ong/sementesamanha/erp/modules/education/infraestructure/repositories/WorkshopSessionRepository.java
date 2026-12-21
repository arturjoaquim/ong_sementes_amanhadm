package br.ong.sementesamanha.erp.modules.education.infraestructure.repositories;

import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WorkshopSessionRepository extends JpaRepository<WorkshopSession, Long> {
    List<WorkshopSession> findTop5ByOrderByCreatedAtDesc();

    Page<WorkshopSession> findByWorkshopIdAndActiveTrueOrderByCreatedAtDesc(Long workshopId, Pageable pageable);

    Page<WorkshopSession> findByWorkshopIdOrderByCreatedAtDesc(Long workshopId, Pageable pageable);

    @Query(
        value = "SELECT s FROM WorkshopSession s JOIN s.participants p JOIN p.workshopEnrollment e WHERE e.student.id = :studentId ORDER BY s.createdAt DESC",
        countQuery = "SELECT COUNT(s) FROM WorkshopSession s JOIN s.participants p JOIN p.workshopEnrollment e WHERE e.student.id = :studentId"
    )
    Page<WorkshopSession> findAttendedSessionsByStudentId(@Param("studentId") Long studentId, Pageable pageable);
}
