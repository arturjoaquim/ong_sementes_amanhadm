package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.person.IndividualPersonDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.person.PersonAddressDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.person.PersonDocumentDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.person.PersonEducationDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.CreateStudentDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.CreateStudentGuardianDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.StudentAbstractDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.IndividualPerson;
import br.ong.sementesamanha.erp.modules.education.domain.entities.LegalGuardian;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Student;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.IndividualPersonMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.StudentMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentGuardianRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentRepository;
import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private IndividualPersonService personService;

    @Mock
    private LegalGuardianService legalGuardianService;

    @Mock
    private StudentGuardianRepository studentGuardianRepository;

    @Mock
    private StudentMapper studentMapper;

    @Mock
    private IndividualPersonMapper individualPersonMapper;

    @InjectMocks
    private StudentService service;

    @Test
    void createShouldPersistStudentWhenAllRequiredFieldsArePresent() {
        CreateStudentDTO dto = validStudentDto();
        IndividualPerson mappedPerson = new IndividualPerson();
        IndividualPerson savedPerson = new IndividualPerson();
        Student mappedStudent = new Student();
        Student savedStudent = new Student();
        savedStudent.setId(10L);
        LegalGuardian guardian = new LegalGuardian();
        guardian.setId(20L);

        when(individualPersonMapper.toDomain(dto.person())).thenReturn(mappedPerson);
        when(personService.create(mappedPerson)).thenReturn(savedPerson);
        when(studentMapper.toDomain(dto)).thenReturn(mappedStudent);
        when(studentRepository.save(mappedStudent)).thenReturn(savedStudent);
        when(legalGuardianService.resolveGuardian(any())).thenReturn(guardian);

        Student result = service.create(dto);

        assertEquals(10L, result.getId());
        verify(studentGuardianRepository).save(any());
    }

    @Test
    void createShouldRejectWhenPersonalIdentityFieldsAreMissing() {
        IndividualPersonDTO basePerson = validPerson();
        CreateStudentDTO withoutSex = withPerson(new IndividualPersonDTO(
                null, basePerson.personName(), basePerson.birthDate(), null, null, null,
                basePerson.raceId(), null, basePerson.address(), null, basePerson.education(), basePerson.documents()
        ));
        CreateStudentDTO withoutRace = withPerson(new IndividualPersonDTO(
                null, basePerson.personName(), basePerson.birthDate(), null, null, null,
                null, basePerson.sexId(), basePerson.address(), null, basePerson.education(), basePerson.documents()
        ));
        CreateStudentDTO withoutCpf = withPerson(new IndividualPersonDTO(
                null, basePerson.personName(), basePerson.birthDate(), null, null, null,
                basePerson.raceId(), basePerson.sexId(), basePerson.address(), null, basePerson.education(),
                List.of(new PersonDocumentDTO(null, 2L, "123456789", null, true))
        ));
        CreateStudentDTO withoutRg = withPerson(new IndividualPersonDTO(
                null, basePerson.personName(), basePerson.birthDate(), null, null, null,
                basePerson.raceId(), basePerson.sexId(), basePerson.address(), null, basePerson.education(),
                List.of(new PersonDocumentDTO(null, 1L, "12345678901", null, true))
        ));

        assertThrows(BusinessException.class, () -> service.create(withoutSex));
        assertThrows(BusinessException.class, () -> service.create(withoutRace));
        assertThrows(BusinessException.class, () -> service.create(withoutCpf));
        assertThrows(BusinessException.class, () -> service.create(withoutRg));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void createShouldRejectWhenAnyAddressFieldIsMissingOrBlank() {
        List<PersonAddressDTO> invalidAddresses = List.of(
                new PersonAddressDTO(" ", "10", "Rua A", "Centro", "São Paulo", null, 25L),
                new PersonAddressDTO("01001-000", "10", "", "Centro", "São Paulo", null, 25L),
                new PersonAddressDTO("01001-000", "", "Rua A", "Centro", "São Paulo", null, 25L),
                new PersonAddressDTO("01001-000", "10", "Rua A", "", "São Paulo", null, 25L),
                new PersonAddressDTO("01001-000", "10", "Rua A", "Centro", "", null, 25L),
                new PersonAddressDTO("01001-000", "10", "Rua A", "Centro", "São Paulo", null, null),
                new PersonAddressDTO("01001-000", "10", "Rua A", "Centro", "São Paulo", null, 0L)
        );

        IndividualPersonDTO basePerson = validPerson();
        for (PersonAddressDTO invalidAddress : invalidAddresses) {
            CreateStudentDTO dto = withPerson(new IndividualPersonDTO(
                    null, basePerson.personName(), basePerson.birthDate(), null, null, null,
                    basePerson.raceId(), basePerson.sexId(), invalidAddress, null, basePerson.education(), basePerson.documents()
            ));
            assertThrows(BusinessException.class, () -> service.create(dto));
        }
        verify(studentRepository, never()).save(any());
    }

    @Test
    void createShouldRejectWhenEnrollmentFieldsAreMissing() {
        CreateStudentDTO withoutTransportGuardian = new CreateStudentDTO(
                validPerson(),
                new StudentAbstractDTO(1L, 1L, false, " "),
                List.of(new CreateStudentGuardianDTO(20L, 1L)),
                new Date(),
                null,
                null
        );
        CreateStudentDTO withoutPeriod = new CreateStudentDTO(
                validPerson(),
                new StudentAbstractDTO(1L, null, false, "Maria"),
                List.of(new CreateStudentGuardianDTO(20L, 1L)),
                new Date(),
                null,
                null
        );
        CreateStudentDTO withoutOrigin = new CreateStudentDTO(
                validPerson(),
                new StudentAbstractDTO(null, 1L, false, "Maria"),
                List.of(new CreateStudentGuardianDTO(20L, 1L)),
                new Date(),
                null,
                null
        );

        assertThrows(BusinessException.class, () -> service.create(withoutTransportGuardian));
        assertThrows(BusinessException.class, () -> service.create(withoutPeriod));
        assertThrows(BusinessException.class, () -> service.create(withoutOrigin));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void createShouldRejectWhenEducationFieldsAreMissing() {
        List<PersonEducationDTO> invalidEducations = List.of(
                new PersonEducationDTO(" ", 1L, 2L, 1L),
                new PersonEducationDTO("Escola Estadual", null, 2L, 1L),
                new PersonEducationDTO("Escola Estadual", 1L, 2L, null),
                new PersonEducationDTO("Escola Estadual", 1L, null, 1L)
        );

        IndividualPersonDTO basePerson = validPerson();
        for (PersonEducationDTO invalidEducation : invalidEducations) {
            CreateStudentDTO dto = withPerson(new IndividualPersonDTO(
                    null, basePerson.personName(), basePerson.birthDate(), null, null, null,
                    basePerson.raceId(), basePerson.sexId(), basePerson.address(), null, invalidEducation, basePerson.documents()
            ));
            BusinessException ex = assertThrows(BusinessException.class, () -> service.create(dto));
            assertTrue(ex.getMessage() != null && !ex.getMessage().isBlank());
        }
        verify(studentRepository, never()).save(any());
    }

    private CreateStudentDTO validStudentDto() {
        return new CreateStudentDTO(
                validPerson(),
                new StudentAbstractDTO(1L, 1L, false, "Maria Silva"),
                List.of(new CreateStudentGuardianDTO(20L, 1L)),
                new Date(),
                null,
                null
        );
    }

    private CreateStudentDTO withPerson(IndividualPersonDTO person) {
        return new CreateStudentDTO(
                person,
                new StudentAbstractDTO(1L, 1L, false, "Maria Silva"),
                List.of(new CreateStudentGuardianDTO(20L, 1L)),
                new Date(),
                null,
                null
        );
    }

    private IndividualPersonDTO validPerson() {
        return new IndividualPersonDTO(
                null,
                "João Pedro",
                new Date(),
                null,
                null,
                null,
                1L,
                1L,
                new PersonAddressDTO("01001-000", "100", "Rua das Flores", "Centro", "São Paulo", null, 25L),
                null,
                new PersonEducationDTO("E.E. Modelo", 1L, 5L, 1L),
                List.of(
                        new PersonDocumentDTO(null, 1L, "123.456.789-01", null, true),
                        new PersonDocumentDTO(null, 2L, "12.345.678-9", null, true)
                )
        );
    }
}
