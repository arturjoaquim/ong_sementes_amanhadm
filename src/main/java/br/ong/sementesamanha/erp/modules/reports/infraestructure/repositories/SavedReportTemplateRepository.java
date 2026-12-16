package br.ong.sementesamanha.erp.modules.reports.infraestructure.repositories;

import br.ong.sementesamanha.erp.modules.reports.domain.entities.SavedReportTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SavedReportTemplateRepository extends JpaRepository<SavedReportTemplate, Long> {

    @Query("SELECT t FROM SavedReportTemplate t WHERE t.createdBy = :userId OR t.shared = true ORDER BY t.name ASC")
    List<SavedReportTemplate> findVisibleForUser(@Param("userId") Long userId);
}
