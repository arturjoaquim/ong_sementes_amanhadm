package br.ong.sementesamanha.erp.modules.education.infraestructure.specifications;

import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.jdbc.GlobalSearchJdbcRepository;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

public class EmployeeSpecification {

    private EmployeeSpecification() {}

    public static Specification<Employee> withSearch(String search) {
        return (root, query, cb) -> {
            String pattern = GlobalSearchJdbcRepository.toContainsPattern(search.trim().toLowerCase());
            var personJoin = root.join("person", JoinType.INNER);
            var basePersonJoin = personJoin.join("basePerson", JoinType.LEFT);
            var contactJoin = basePersonJoin.join("contact", JoinType.LEFT);

            Predicate nameMatch = cb.like(cb.lower(personJoin.get("personName")), pattern, '\\');
            Predicate emailMatch = cb.like(cb.lower(cb.coalesce(contactJoin.get("email"), "")), pattern, '\\');

            return cb.or(nameMatch, emailMatch);
        };
    }
}
