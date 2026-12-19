package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;

import br.ong.sementesamanha.erp.modules.education.application.dtos.guardian.CreateLegalGuardianDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.guardian.LegalGuardianResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.guardian.UpdateLegalGuardianDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.CreateStudentGuardianDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.IndividualPerson;
import br.ong.sementesamanha.erp.modules.education.domain.entities.LegalGuardian;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.IndividualPersonMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.LegalGuardianMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.LegalGuardianRepository;
import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LegalGuardianService {

    private final LegalGuardianRepository repository;
    private final IndividualPersonService personService;
    private final IndividualPersonMapper personMapper;
    private final LegalGuardianMapper guardianMapper;

    public LegalGuardianService(LegalGuardianRepository repository, 
                                IndividualPersonService personService,
                                IndividualPersonMapper personMapper,
                                LegalGuardianMapper guardianMapper) {
        this.repository = repository;
        this.personService = personService;
        this.personMapper = personMapper;
        this.guardianMapper = guardianMapper;
    }

    @Transactional
    public LegalGuardianResponseDTO create(CreateLegalGuardianDTO dto) {
        return guardianMapper.toDTO(createEntity(dto));
    }

    /**
     * Persists a new legal guardian and its underlying person within the caller's transaction.
     */
    @Transactional
    public LegalGuardian createEntity(CreateLegalGuardianDTO dto) {
        IndividualPerson person = personMapper.toDomain(dto.person());
        IndividualPerson savedPerson = personService.create(person);

        LegalGuardian guardian = new LegalGuardian();
        guardian.setPerson(savedPerson);

        return repository.save(guardian);
    }

    /**
     * Resolves an existing guardian by ID or creates a new one atomically from inline data.
     */
    @Transactional
    public LegalGuardian resolveGuardian(CreateStudentGuardianDTO link) {
        if (link.guardianId() != null) {
            return repository.findById(link.guardianId())
                    .orElseThrow(() -> new ResourceNotFoundException("Responsável legal não encontrado com o id: " + link.guardianId()));
        }
        if (link.guardian() != null) {
            return createEntity(link.guardian());
        }
        throw new BusinessException("O responsável legal deve informar o guardianId ou os dados completos.");
    }

    @Transactional
    public LegalGuardian update(Long id, UpdateLegalGuardianDTO dto) {
        LegalGuardian existingGuardian = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Responsável legal não encontrado com o id: " + id));

        if (dto.person() != null && existingGuardian.getPerson() != null) {
            personService.update(existingGuardian.getPerson().getId(), dto.person());
        }

        return repository.save(existingGuardian);
    }
    
    public LegalGuardian findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Responsável legal não encontrado com o id: " + id));
    }
}
