package br.ong.sementesamanha.erp.modules.education.infraestructure.specifications;

import br.ong.sementesamanha.erp.modules.education.domain.entities.Employee;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.domain.entities.UserGroup;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.jdbc.GlobalSearchJdbcRepository;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

public class UserSpecification {

    public static Specification<User> withLoginAndGroups(String login) {
        return (root, query, cb) -> {
            // A verificação do tipo de resultado previne que o fetch seja aplicado em queries de contagem.
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                root.fetch("userGroups", JoinType.LEFT).fetch("group", JoinType.LEFT);
            }
            return cb.equal(root.get("login"), login);
        };
    }

    public static Specification<User> withSearch(String search) {
        return (root, query, cb) -> {
            String pattern = GlobalSearchJdbcRepository.toContainsPattern(search.trim().toLowerCase());

            Predicate loginMatch = cb.like(cb.lower(root.get("login")), pattern, '\\');

            Subquery<Long> employeeSubquery = query.subquery(Long.class);
            Root<Employee> empRoot = employeeSubquery.from(Employee.class);
            employeeSubquery.select(cb.literal(1L));
            employeeSubquery.where(
                    cb.equal(empRoot.get("systemUser").get("id"), root.get("id")),
                    cb.like(cb.lower(empRoot.get("person").get("personName")), pattern, '\\')
            );

            Subquery<Long> roleSubquery = query.subquery(Long.class);
            Root<UserGroup> ugRoot = roleSubquery.from(UserGroup.class);
            roleSubquery.select(cb.literal(1L));
            roleSubquery.where(
                    cb.equal(ugRoot.get("user").get("id"), root.get("id")),
                    cb.like(cb.lower(ugRoot.get("group").get("name")), pattern, '\\')
            );

            return cb.or(loginMatch, cb.exists(employeeSubquery), cb.exists(roleSubquery));
        };
    }
}
