package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.person.*;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.*;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Student;
import br.ong.sementesamanha.erp.modules.education.domain.entities.User;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.IndividualPersonMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.StudentMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentGuardianRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.security.SecurityRoles;
import br.ong.sementesamanha.erp.modules.education.infraestructure.security.UserDetailsImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentServiceLgpdTest {

    @Mock
    private StudentRepository studentRepository;
    @Mock
    private StudentGuardianRepository studentGuardianRepository;
    @Mock
    private IndividualPersonService personService;
    @Mock
    private IndividualPersonMapper individualPersonMapper;
    @Mock
    private StudentMapper studentMapper;

    @InjectMocks
    private StudentService studentService;

    private StudentDetailsResponseDTO fullDto;

    @BeforeEach
    void setUp() {
        IndividualPersonDTO person = new IndividualPersonDTO(
                10L,
                "Joao da Silva",
                new Date(),
                "Maria da Silva",
                "Jose da Silva",
                1L,
                2L,
                1L,
                new PersonAddressDTO("Rua A", "10", null, "Centro", "SP", "SP", "01000-000"),
                new PersonContactDTO("11999999999", "joao@example.com", false, null),
                new PersonEducationDTO("Escola X", 1L, 1L, 1L),
                List.of(new PersonDocumentDTO(1L, 1L, "12345678901", null, true))
        );
        fullDto = new StudentDetailsResponseDTO(
                1L,
                person,
                new Date(),
                "ATIVO",
                95.0,
                1L,
                1L,
                true,
                "Maria",
                new PersonContactDTO("11988888888", null, false, null),
                List.of(),
                new StudentHealthResponseDTO(1L, "UBS Centro", false, null, List.of(), List.of()),
                new HomeConditionResponseDTO(1L, null, 1L, false, false),
                List.of(new SocialInteractionResponseDTO(1L, 1, "Obs")),
                List.of(new StudentGuardianResponseDTO()),
                List.of()
        );

        Student student = new Student();
        student.setId(1L);
        when(studentRepository.findOne(any(Specification.class))).thenReturn(Optional.of(student));
        when(studentMapper.toDetails(student)).thenReturn(fullDto);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateWithRoles(String... roles) {
        User user = new User();
        user.setId(99L);
        user.setLogin("tester");
        var authorities = java.util.Arrays.stream(roles)
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                .toList();
        var auth = new UsernamePasswordAuthenticationToken(new UserDetailsImpl(user), null, authorities);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void basicViewRedactsPersonalAndSensitiveData() {
        authenticateWithRoles(SecurityRoles.VISUALIZAR_ALUNOS);

        StudentDetailsResponseDTO result = studentService.getStudentDetails(1L).orElseThrow();

        assertEquals("Joao da Silva", result.personData().personName());
        assertNotNull(result.personData().education());
        assertNull(result.personData().birthDate());
        assertNull(result.personData().address());
        assertNull(result.personData().contact());
        assertTrue(result.personData().documents().isEmpty());
        assertNotNull(result.emergencyContact());
        assertTrue(result.guardianRelashionship().isEmpty());
        assertNull(result.personData().raceId());
        assertNull(result.healthData());
        assertNull(result.dwellingCondition());
        assertTrue(result.socialInteractions().isEmpty());
    }

    @Test
    void personalRoleShowsPersonalDataButStillRedactsSensitiveData() {
        authenticateWithRoles(SecurityRoles.VISUALIZAR_ALUNOS, SecurityRoles.VISUALIZAR_DADOS_PESSOAIS_ALUNOS);

        StudentDetailsResponseDTO result = studentService.getStudentDetails(1L).orElseThrow();

        assertNotNull(result.personData().birthDate());
        assertNotNull(result.personData().address());
        assertFalse(result.personData().documents().isEmpty());
        assertFalse(result.guardianRelashionship().isEmpty());
        assertNull(result.personData().raceId());
        assertNull(result.healthData());
        assertNull(result.dwellingCondition());
    }

    @Test
    void sensitiveRoleShowsSensitiveDataButRedactsPersonalData() {
        authenticateWithRoles(SecurityRoles.VISUALIZAR_ALUNOS, SecurityRoles.VISUALIZAR_DADOS_SENSIVEIS_ALUNOS);

        StudentDetailsResponseDTO result = studentService.getStudentDetails(1L).orElseThrow();

        assertNull(result.personData().birthDate());
        assertNull(result.personData().address());
        assertEquals(2L, result.personData().raceId());
        assertNotNull(result.healthData());
        assertNotNull(result.dwellingCondition());
        assertFalse(result.socialInteractions().isEmpty());
    }

    @Test
    void adminAloneDoesNotSeePersonalOrSensitiveFields() {
        authenticateWithRoles(SecurityRoles.ADMIN);

        StudentDetailsResponseDTO result = studentService.getStudentDetails(1L).orElseThrow();

        assertNull(result.personData().birthDate());
        assertNull(result.personData().address());
        assertNull(result.personData().raceId());
        assertNull(result.healthData());
        assertNull(result.dwellingCondition());
        assertTrue(result.socialInteractions().isEmpty());
    }

    @Test
    void userWithPersonalAndSensitiveRolesSeesAllFields() {
        authenticateWithRoles(
                SecurityRoles.VISUALIZAR_DADOS_PESSOAIS_ALUNOS,
                SecurityRoles.VISUALIZAR_DADOS_SENSIVEIS_ALUNOS
        );

        StudentDetailsResponseDTO result = studentService.getStudentDetails(1L).orElseThrow();

        assertNotNull(result.personData().birthDate());
        assertNotNull(result.healthData());
        assertNotNull(result.dwellingCondition());
        assertEquals(2L, result.personData().raceId());
    }
}
