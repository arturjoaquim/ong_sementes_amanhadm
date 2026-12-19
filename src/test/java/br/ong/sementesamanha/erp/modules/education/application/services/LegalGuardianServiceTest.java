package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.guardian.CreateLegalGuardianDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.person.IndividualPersonDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.CreateStudentGuardianDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.IndividualPerson;
import br.ong.sementesamanha.erp.modules.education.domain.entities.LegalGuardian;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.IndividualPersonMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.LegalGuardianMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.LegalGuardianRepository;
import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LegalGuardianServiceTest {

    @Mock
    private LegalGuardianRepository repository;

    @Mock
    private IndividualPersonService personService;

    @Mock
    private IndividualPersonMapper personMapper;

    @Mock
    private LegalGuardianMapper guardianMapper;

    @InjectMocks
    private LegalGuardianService service;

    @Test
    void resolveGuardianShouldReturnExistingGuardianWhenGuardianIdIsProvided() {
        LegalGuardian existing = new LegalGuardian();
        existing.setId(42L);
        when(repository.findById(42L)).thenReturn(Optional.of(existing));

        LegalGuardian result = service.resolveGuardian(new CreateStudentGuardianDTO(42L, 1L));

        assertEquals(42L, result.getId());
        verify(personService, never()).create(any());
    }

    @Test
    void resolveGuardianShouldCreateGuardianAtomicallyWhenInlineGuardianIsProvided() {
        IndividualPersonDTO personDto = mock(IndividualPersonDTO.class);
        CreateLegalGuardianDTO guardianDto = new CreateLegalGuardianDTO(personDto);
        IndividualPerson mappedPerson = new IndividualPerson();
        IndividualPerson savedPerson = new IndividualPerson();
        LegalGuardian savedGuardian = new LegalGuardian();
        savedGuardian.setId(99L);

        when(personMapper.toDomain(personDto)).thenReturn(mappedPerson);
        when(personService.create(mappedPerson)).thenReturn(savedPerson);
        when(repository.save(any(LegalGuardian.class))).thenReturn(savedGuardian);

        LegalGuardian result = service.resolveGuardian(new CreateStudentGuardianDTO(null, guardianDto, 2L));

        assertEquals(99L, result.getId());
        verify(personService).create(mappedPerson);
        verify(repository).save(any(LegalGuardian.class));
    }

    @Test
    void resolveGuardianShouldThrowWhenNeitherGuardianIdNorGuardianDataIsProvided() {
        assertThrows(
                BusinessException.class,
                () -> service.resolveGuardian(new CreateStudentGuardianDTO(null, null, 1L))
        );
    }
}
