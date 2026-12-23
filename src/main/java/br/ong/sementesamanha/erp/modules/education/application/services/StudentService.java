package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;

import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.person.IndividualPersonDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.person.PersonAddressDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.person.PersonDocumentDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.person.PersonEducationDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.*;
import br.ong.sementesamanha.erp.modules.education.domain.entities.IndividualPerson;
import br.ong.sementesamanha.erp.modules.education.domain.entities.LegalGuardian;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Student;
import br.ong.sementesamanha.erp.modules.education.domain.entities.StudentGuardian;
import br.ong.sementesamanha.erp.modules.education.domain.entities.StudentGuardianId;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopEnrollment;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopSession;
import br.ong.sementesamanha.erp.modules.education.domain.filters.StudentFilter;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.IndividualPersonMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.StudentMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentGuardianRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopEnrollmentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopSessionRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.security.SecurityRoles;
import br.ong.sementesamanha.erp.modules.education.infraestructure.specifications.StudentSpecification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class StudentService {

    private static final long CPF_DOCUMENT_TYPE_ID = 1L;
    private static final long RG_DOCUMENT_TYPE_ID = 2L;

    private final StudentRepository studentRepository;
    private final IndividualPersonService personService;
    private final LegalGuardianService legalGuardianService;
    private final StudentGuardianRepository studentGuardianRepository;
    private final WorkshopEnrollmentRepository workshopEnrollmentRepository;
    private final WorkshopSessionRepository workshopSessionRepository;
    private final StudentMapper studentMapper;
    private final IndividualPersonMapper individualPersonMapper;

    public StudentService(StudentRepository studentRepository, 
                          IndividualPersonService personService,
                          LegalGuardianService legalGuardianService,
                          StudentGuardianRepository studentGuardianRepository,
                          WorkshopEnrollmentRepository workshopEnrollmentRepository,
                          WorkshopSessionRepository workshopSessionRepository,
                          StudentMapper studentMapper,
                          IndividualPersonMapper individualPersonMapper) {
        this.studentRepository = studentRepository;
        this.personService = personService;
        this.legalGuardianService = legalGuardianService;
        this.studentGuardianRepository = studentGuardianRepository;
        this.workshopEnrollmentRepository = workshopEnrollmentRepository;
        this.workshopSessionRepository = workshopSessionRepository;
        this.studentMapper = studentMapper;
        this.individualPersonMapper = individualPersonMapper;
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<StudentPreviewResponseDTO> getStudentsPreview(StudentFilter filter, Pageable pageable) {
        Page<Student> pagedIds = studentRepository.findAll(StudentSpecification.withFilter(filter), pageable);
        List<Long> ids = pagedIds.getContent().stream().map(Student::getId).toList();
        if (ids.isEmpty()) {
            return new PagedResponseDTO<>(
                    List.of(),
                    pagedIds.getNumber(),
                    pagedIds.getSize(),
                    pagedIds.getTotalElements(),
                    pagedIds.getTotalPages()
            );
        }

        Specification<Student> fetchByIds = StudentSpecification.fetchForPreview()
                .and((root, query, cb) -> root.get("id").in(ids));
        Map<Long, Student> byId = studentRepository.findAll(fetchByIds).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity()));

        List<StudentPreviewResponseDTO> content = ids.stream()
                .map(byId::get)
                .map(studentMapper::toPreview)
                .toList();

        return new PagedResponseDTO<>(
                content,
                pagedIds.getNumber(),
                pagedIds.getSize(),
                pagedIds.getTotalElements(),
                pagedIds.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public Optional<StudentDetailsResponseDTO> getStudentDetails(Long id) {
        Specification<Student> spec = Specification.where((root, query, cb) -> cb.equal(root.get("id"), id));
        spec = spec.and(StudentSpecification.fetchForDetails());
        
        return studentRepository.findOne(spec)
                .map(studentMapper::toDetails)
                .map(this::filterStudentDetailsByPermissions);
    }

    private StudentDetailsResponseDTO filterStudentDetailsByPermissions(StudentDetailsResponseDTO dto) {
        if (SecurityRoles.getAuthenticatedUser() == null) {
            return dto;
        }
        boolean canViewPersonal = SecurityRoles.hasAnyRole(
                SecurityRoles.VISUALIZAR_DADOS_PESSOAIS_ALUNOS
        );
        boolean canViewSensitive = SecurityRoles.hasAnyRole(
                SecurityRoles.VISUALIZAR_DADOS_SENSIVEIS_ALUNOS
        );
        if (canViewPersonal && canViewSensitive) {
            return dto;
        }

        IndividualPersonDTO person = dto.personData();
        IndividualPersonDTO filteredPerson = person == null ? null : new IndividualPersonDTO(
                person.id(),
                person.personName(),
                canViewPersonal ? person.birthDate() : null,
                canViewPersonal ? person.motherName() : null,
                canViewPersonal ? person.fatherName() : null,
                canViewPersonal ? person.naturalnessId() : null,
                canViewSensitive ? person.raceId() : null,
                person.sexId(),
                canViewPersonal ? person.address() : null,
                canViewPersonal ? person.contact() : null,
                person.education(),
                canViewPersonal ? person.documents() : Collections.emptyList()
        );

        return new StudentDetailsResponseDTO(
                dto.id(),
                filteredPerson,
                dto.enrollmentDate(),
                dto.status(),
                dto.attendance(),
                dto.periodId(),
                dto.registrationOriginId(),
                dto.accompaniedStatus(),
                canViewPersonal ? dto.transportGuardianName() : null,
                dto.emergencyContact(),
                dto.notes(),
                canViewSensitive ? dto.healthData() : null,
                canViewSensitive ? dto.dwellingCondition() : null,
                canViewSensitive ? dto.socialInteractions() : Collections.emptyList(),
                canViewPersonal ? dto.guardianRelashionship() : Collections.emptyList(),
                dto.socialActivities()
        );
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<StudentWorkshopDTO> getStudentWorkshops(Long studentId, Pageable pageable) {
        requireStudentExists(studentId);
        Page<StudentWorkshopDTO> page = workshopEnrollmentRepository
                .findByStudentIdAndActiveTrueOrderByCreatedAtDesc(studentId, pageable)
                .map(StudentService::toWorkshopDTO);
        return PagedResponseDTO.from(page);
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<StudentAttendedSessionDTO> getStudentAttendedSessions(Long studentId, Pageable pageable) {
        requireStudentExists(studentId);
        Page<StudentAttendedSessionDTO> page = workshopSessionRepository
                .findAttendedSessionsByStudentId(studentId, pageable)
                .map(StudentService::toAttendedSessionDTO);
        return PagedResponseDTO.from(page);
    }

    private void requireStudentExists(Long studentId) {
        if (!studentRepository.existsById(studentId)) {
            throw new ResourceNotFoundException("Estudante não encontrado com o id: " + studentId);
        }
    }

    private static StudentWorkshopDTO toWorkshopDTO(WorkshopEnrollment enrollment) {
        return new StudentWorkshopDTO(
                enrollment.getWorkshop() != null ? enrollment.getWorkshop().getId() : null,
                enrollment.getWorkshop() != null ? enrollment.getWorkshop().getName() : null,
                enrollment.getActive(),
                enrollment.getCreatedAt()
        );
    }

    private static StudentAttendedSessionDTO toAttendedSessionDTO(WorkshopSession session) {
        String educatorName = (session.getResponsibleEducator() != null && session.getResponsibleEducator().getPerson() != null)
                ? session.getResponsibleEducator().getPerson().getPersonName()
                : null;
        return new StudentAttendedSessionDTO(
                session.getId(),
                session.getWorkshop() != null ? session.getWorkshop().getId() : null,
                session.getWorkshop() != null ? session.getWorkshop().getName() : null,
                session.getDescription(),
                educatorName,
                session.getCreatedAt()
        );
    }

    @Transactional
    public Student create(CreateStudentDTO dto) {
        validateCreateRequest(dto);

        IndividualPerson person = individualPersonMapper.toDomain(dto.person());
        IndividualPerson savedPerson = personService.create(person);
        
        Student student = studentMapper.toDomain(dto);
        student.setPerson(savedPerson);
        student.setActive(true);
        
        Student savedStudent = studentRepository.save(student);

        for (CreateStudentGuardianDTO link : dto.guardians()) {
            LegalGuardian guardian = legalGuardianService.resolveGuardian(link);
            
            StudentGuardian joinEntry = new StudentGuardian();
            joinEntry.setId(new StudentGuardianId(savedStudent.getId(), guardian.getId()));
            joinEntry.setStudent(savedStudent);
            joinEntry.setGuardian(guardian);
            joinEntry.setKinshipId(link.kinshipId());
            
            studentGuardianRepository.save(joinEntry);
        }

        return savedStudent;
    }

    @Transactional
    public Student update(Long id, UpdateStudentDTO dto) {
        Student existingStudent = studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Estudante não encontrado com o id: " + id));
        
        studentMapper.updateDomainFromDTO(existingStudent,dto);

        if (dto.person() != null && existingStudent.getPerson() != null) {
            personService.update(existingStudent.getPerson().getId(), dto.person());
        }
        
        return studentRepository.save(existingStudent);
    }

    @Transactional
    public void inactivate(Long id) {
        Student existingStudent = studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Estudante não encontrado com o id: " + id));
        existingStudent.setActive(false);
        studentRepository.save(existingStudent);
    }

    private void validateCreateRequest(CreateStudentDTO dto) {
        requireNonNull(dto, "Os dados do estudante são obrigatórios.");
        validatePersonData(dto.person());
        validateEnrollmentData(dto.studentData());
        if (dto.guardians() == null || dto.guardians().isEmpty()) {
            throw new BusinessException("O estudante deve possuir pelo menos um responsável legal.");
        }
    }

    private void validatePersonData(IndividualPersonDTO person) {
        requireNonNull(person, "Os dados pessoais do estudante são obrigatórios.");
        requireNonNull(person.sexId(), "O gênero do estudante é obrigatório.");
        requireNonNull(person.raceId(), "A raça/etnia do estudante é obrigatória.");
        validateRequiredDocument(person.documents(), CPF_DOCUMENT_TYPE_ID, "O CPF do estudante é obrigatório.");
        validateRequiredDocument(person.documents(), RG_DOCUMENT_TYPE_ID, "O RG do estudante é obrigatório.");
        validateAddress(person.address());
        validateEducation(person.education());
    }

    private void validateAddress(PersonAddressDTO address) {
        requireNonNull(address, "O endereço do estudante é obrigatório.");
        requireNotBlank(address.cep(), "O CEP é obrigatório.");
        requireNotBlank(address.street(), "A rua é obrigatória.");
        requireNotBlank(address.streetNumber(), "O número do endereço é obrigatório.");
        requireNotBlank(address.neighborhood(), "O bairro é obrigatório.");
        requireNotBlank(address.city(), "A cidade é obrigatória.");
        requireNonNull(address.ufId(), "O estado (UF) é obrigatório.");
        if (address.ufId() <= 0) {
            throw new BusinessException("O estado (UF) é inválido.");
        }
    }

    private void validateEnrollmentData(StudentAbstractDTO studentData) {
        requireNonNull(studentData, "Os dados da inscrição são obrigatórios.");
        requireNotBlank(studentData.transportResponsibleName(), "O nome do acompanhante é obrigatório.");
        requireNonNull(studentData.periodId(), "O período da inscrição é obrigatório.");
        requireNonNull(studentData.registrationOriginId(), "A origem da inscrição é obrigatória.");
    }

    private void validateEducation(PersonEducationDTO education) {
        requireNonNull(education, "Os dados acadêmicos são obrigatórios.");
        requireNotBlank(education.institution(), "O nome da instituição de ensino é obrigatório.");
        requireNonNull(education.periodId(), "O período acadêmico é obrigatório.");
        requireNonNull(education.educationStatusId(), "O status de ensino é obrigatório.");
        requireNonNull(education.educationLevelId(), "O ano letivo é obrigatório.");
    }

    private static void validateRequiredDocument(List<PersonDocumentDTO> documents, long documentTypeId, String message) {
        boolean present = documents != null && documents.stream()
                .anyMatch(doc -> doc != null
                        && Long.valueOf(documentTypeId).equals(doc.documentTypeId())
                        && doc.number() != null
                        && !doc.number().isBlank());
        if (!present) {
            throw new BusinessException(message);
        }
    }

    private static void requireNonNull(Object value, String message) {
        if (value == null) {
            throw new BusinessException(message);
        }
    }

    private static void requireNotBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(message);
        }
    }

    public Student findById(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Estudante não encontrado com o id: " + id));
    }
}
