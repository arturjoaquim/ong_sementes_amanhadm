package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.UpdateWorkshopSessionDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Workshop;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopSession;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.WorkshopMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.*;
import br.ong.sementesamanha.erp.modules.education.infraestructure.security.SecurityRoles;
import br.ong.sementesamanha.erp.modules.education.infraestructure.security.UserDetailsImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkshopServiceSessionAuthorizationTest {

    @Mock private WorkshopRepository workshopRepository;
    @Mock private WorkshopSessionRepository sessionRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private StudentRepository studentRepository;
    @Mock private WorkshopEnrollmentRepository enrollmentRepository;
    @Mock private WorkshopMapper workshopMapper;
    @Mock private FileStorageService fileStorageService;

    @InjectMocks
    private WorkshopService workshopService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(Long userId, String... roles) {
        User user = new User();
        user.setId(userId);
        user.setLogin("user-" + userId);
        var authorities = java.util.Arrays.stream(roles)
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                .toList();
        var auth = new UsernamePasswordAuthenticationToken(new UserDetailsImpl(user), null, authorities);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void criarSessoesUserCanEditOwnSession() {
        authenticate(10L, SecurityRoles.CRIAR_E_EDITAR_SESSOES_PROPRIAS);

        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setCreatedBy(10L);
        session.setWorkshop(new Workshop());
        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkshopSession updated = workshopService.updateSession(5L, new UpdateWorkshopSessionDTO("Nova desc", null));
        assertEquals("Nova desc", updated.getDescription());
    }

    @Test
    void criarSessoesUserCannotEditOtherUsersSession() {
        authenticate(10L, SecurityRoles.CRIAR_E_EDITAR_SESSOES_PROPRIAS);

        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setCreatedBy(99L);
        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));

        assertThrows(AccessDeniedException.class,
                () -> workshopService.updateSession(5L, new UpdateWorkshopSessionDTO("Nova desc", null)));
    }

    @Test
    void adminAloneCannotEditOtherUsersSession() {
        authenticate(10L, SecurityRoles.ADMIN);

        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setCreatedBy(99L);
        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));

        assertThrows(AccessDeniedException.class,
                () -> workshopService.updateSession(5L, new UpdateWorkshopSessionDTO("Admin desc", null)));
    }

    @Test
    void gerenciarOficinasUserCanEditAnySession() {
        authenticate(10L, SecurityRoles.GERENCIAR_OFICINAS);

        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setCreatedBy(99L);
        session.setWorkshop(new Workshop());
        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkshopSession updated = workshopService.updateSession(5L, new UpdateWorkshopSessionDTO("Coord desc", null));
        assertEquals("Coord desc", updated.getDescription());
    }

    @Test
    void inactivateSessionSetsActiveFalse() {
        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setActive(true);
        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));

        workshopService.inactivateSession(5L);

        assertFalse(session.isActive());
        verify(sessionRepository).save(session);
    }

    @Test
    void professorCannotUpdatePresencesOnAnotherUsersSession() {
        authenticate(10L, SecurityRoles.REGISTRAR_PRESENCAS_SESSOES_PROPRIAS);

        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setCreatedBy(99L);
        session.setParticipants(new java.util.ArrayList<>());
        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));

        assertThrows(
                AccessDeniedException.class,
                () -> workshopService.updateSessionPresences(5L, java.util.Collections.emptyList())
        );
    }
}
