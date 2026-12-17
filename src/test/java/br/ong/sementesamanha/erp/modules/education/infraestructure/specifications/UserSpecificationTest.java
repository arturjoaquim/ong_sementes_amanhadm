package br.ong.sementesamanha.erp.modules.education.infraestructure.specifications;

import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

class UserSpecificationTest {

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void withLoginAndGroupsShouldFetchUserGroupsAndGroup() {
        Root<User> root = mock(Root.class);
        CriteriaQuery<User> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Fetch userGroupsFetch = mock(Fetch.class);
        Fetch groupFetch = mock(Fetch.class);
        Path loginPath = mock(Path.class);
        Predicate expectedPredicate = mock(Predicate.class);

        when(query.getResultType()).thenReturn(User.class);
        when(root.fetch("userGroups", JoinType.LEFT)).thenReturn(userGroupsFetch);
        when(userGroupsFetch.fetch("group", JoinType.LEFT)).thenReturn(groupFetch);
        when(root.get("login")).thenReturn(loginPath);
        when(cb.equal(loginPath, "admin")).thenReturn(expectedPredicate);

        Predicate result = UserSpecification.withLoginAndGroups("admin").toPredicate(root, query, cb);

        assertSame(expectedPredicate, result);
        verify(root).fetch("userGroups", JoinType.LEFT);
        verify(userGroupsFetch).fetch("group", JoinType.LEFT);
        verify(root, never()).fetch("groups", JoinType.LEFT);
    }
}
