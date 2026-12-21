package br.ong.sementesamanha.erp.modules.education.infraestructure.security;

import br.ong.sementesamanha.erp.modules.education.application.dtos.user.UserDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.AccessGroup;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Policy;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.AccessGroupMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserDetailsImplAndMapperTest {

    @Test
    void getAuthoritiesShouldExpandRolesIntoPoliciesWithoutAdminBypass() {
        Policy p1 = policy(1L, SecurityRoles.VISUALIZAR_OFICINAS);
        Policy p2 = policy(2L, SecurityRoles.REGISTRAR_PRESENCAS_SESSOES_PROPRIAS);

        AccessGroup professor = new AccessGroup();
        professor.setId(4L);
        professor.setName("PROFESSOR");
        professor.setPolicies(Set.of(p1, p2));

        User user = new User();
        user.setId(10L);
        user.setLogin("prof");
        user.setActive(true);
        user.setGroups(Set.of(professor));

        UserDetailsImpl details = new UserDetailsImpl(user);
        Set<String> authorities = details.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(java.util.stream.Collectors.toSet());

        assertTrue(authorities.contains("ROLE_" + SecurityRoles.VISUALIZAR_OFICINAS));
        assertTrue(authorities.contains("ROLE_" + SecurityRoles.REGISTRAR_PRESENCAS_SESSOES_PROPRIAS));
        assertFalse(authorities.contains("ROLE_PROFESSOR"));
        assertFalse(authorities.contains("ROLE_ADMIN"));
    }

    @Test
    void userMapperShouldIncludeResolvedPoliciesListInUserDTO() {
        Policy p1 = policy(1L, SecurityRoles.MATRICULAR_OFICINAS);
        Policy p2 = policy(2L, SecurityRoles.VISUALIZAR_ALUNOS);

        AccessGroup secretaria = new AccessGroup();
        secretaria.setId(6L);
        secretaria.setName("SECRETARIA");
        secretaria.setDescription("Secretaria");
        secretaria.setPolicies(Set.of(p1, p2));

        User user = new User();
        user.setId(20L);
        user.setLogin("sec");
        user.setActive(true);
        user.setGroups(Set.of(secretaria));

        UserMapper mapper = new UserMapper(new AccessGroupMapper());
        UserDTO dto = mapper.toDTO(user);

        assertEquals(1, dto.accessGroups().size());
        assertEquals("SECRETARIA", dto.accessGroups().getFirst().name());
        assertEquals(2, dto.policies().size());
        assertTrue(dto.policies().contains(SecurityRoles.MATRICULAR_OFICINAS));
        assertTrue(dto.policies().contains(SecurityRoles.VISUALIZAR_ALUNOS));
    }

    private static Policy policy(Long id, String name) {
        Policy p = new Policy();
        p.setId(id);
        p.setName(name);
        p.setDescription(name);
        return p;
    }
}
