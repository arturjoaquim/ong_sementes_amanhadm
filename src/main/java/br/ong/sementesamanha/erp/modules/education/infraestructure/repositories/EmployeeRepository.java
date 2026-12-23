package br.ong.sementesamanha.erp.modules.education.infraestructure.repositories;

import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    @EntityGraph(attributePaths = {"person"})
    Optional<Employee> findBySystemUserId(Long userId);

    @EntityGraph(attributePaths = {"person", "person.basePerson", "person.basePerson.contact", "systemUser"})
    Optional<Employee> findByPersonBasePersonContactEmailIgnoreCaseAndSystemUserIsNotNull(String email);

    @EntityGraph(attributePaths = {"person"})
    List<Employee> findAllBySystemUserIdIn(Collection<Long> userIds);

    List<Employee> findTop5ByOrderByCreatedAtDesc();
}
