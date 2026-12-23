package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.shared.exceptions.BusinessException;
import br.ong.sementesamanha.erp.shared.exceptions.ConflictException;
import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;

import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.*;
import br.ong.sementesamanha.erp.modules.education.domain.entities.*;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.WorkshopMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.security.SecurityRoles;
import org.springframework.security.access.AccessDeniedException;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class WorkshopService {

    private static final Pattern HTTPS_S3_PATTERN =
            Pattern.compile("^https://([^.]+)\\.s3(?:\\.[^.]+)?\\.amazonaws\\.com/(.+)$");

    private final WorkshopRepository workshopRepository;
    private final WorkshopSessionRepository sessionRepository;
    private final EmployeeRepository employeeRepository;
    private final StudentRepository studentRepository;
    private final WorkshopEnrollmentRepository enrollmentRepository;
    private final WorkshopMapper workshopMapper;
    private final FileStorageService fileStorageService;

    public WorkshopService(WorkshopRepository workshopRepository,
                           WorkshopSessionRepository sessionRepository,
                           EmployeeRepository employeeRepository,
                           StudentRepository studentRepository,
                           WorkshopEnrollmentRepository enrollmentRepository,
                           WorkshopMapper workshopMapper,
                           FileStorageService fileStorageService) {
        this.workshopRepository = workshopRepository;
        this.sessionRepository = sessionRepository;
        this.employeeRepository = employeeRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.workshopMapper = workshopMapper;
        this.fileStorageService = fileStorageService;
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<WorkshopPreviewResponseDTO> getAllPreviews(Pageable pageable) {
        return getAllPreviews(null, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<WorkshopPreviewResponseDTO> getAllPreviews(String search, Pageable pageable) {
        Page<Workshop> resultPage = (search != null && search.trim().length() >= GlobalSearchService.MIN_QUERY_LENGTH)
                ? workshopRepository.findByNameContainingIgnoreCase(search.trim(), pageable)
                : workshopRepository.findAll(pageable);
        return PagedResponseDTO.from(resultPage.map(workshopMapper::toPreview));
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<WorkshopSessionDTO> getWorkshopSessions(Long workshopId, Pageable pageable) {
        Page<WorkshopSessionDTO> page = sessionRepository
                .findByWorkshopIdAndActiveTrueOrderByCreatedAtDesc(workshopId, pageable)
                .map(workshopMapper::toSessionDTO);
        return PagedResponseDTO.from(page);
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<WorkshopParticipantResponseDTO> getWorkshopEnrollments(Long workshopId, Pageable pageable) {
        Page<WorkshopParticipantResponseDTO> page = enrollmentRepository
                .findByWorkshopIdOrderByCreatedAtDesc(workshopId, pageable)
                .map(workshopMapper::toParticipantDTO);
        return PagedResponseDTO.from(page);
    }

    @Transactional(readOnly = true)
    public WorkshopDetailsResponseDTO findById(Long id) {
        return workshopRepository.findById(id)
                .map(workshopMapper::toDetails)
                .orElseThrow(() -> new ResourceNotFoundException("Oficina não encontrada com o id: " + id));
    }

    @Transactional
    public Workshop create(CreateWorkshopDTO dto) {
        Workshop workshop = new Workshop();
        workshop.setName(dto.name());
        workshop.setEnrollmentLimit(dto.enrollmentLimit());
        workshop.setActive(dto.active());
        return workshopRepository.save(workshop);
    }

    @Transactional
    public WorkshopSession createSession(CreateWorkshopSessionDTO dto) {
        Workshop workshop = workshopRepository.findById(dto.workshopId())
                .orElseThrow(() -> new ResourceNotFoundException("Oficina não encontrada com o id: " + dto.workshopId()));

        Employee educator = employeeRepository.findById(dto.responsibleEducatorId())
                .orElseThrow(() -> new ResourceNotFoundException("Educador não encontrado com o id: " + dto.responsibleEducatorId()));

        WorkshopSession session = new WorkshopSession();
        session.setWorkshop(workshop);
        session.setDescription(dto.description());
        session.setAttendanceListLink(dto.attendanceListLink());
        session.setResponsibleEducator(educator);

        populateSessionParticipants(session, workshop, dto.studentIds());

        return sessionRepository.save(session);
    }

    @Transactional
    public WorkshopSession updateSession(Long sessionId, UpdateWorkshopSessionDTO dto) {
        WorkshopSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Sessão não encontrada com o id: " + sessionId));

        requireSessionPermission(
                session,
                SecurityRoles.GERENCIAR_OFICINAS,
                "Você só pode editar sessões criadas por você."
        );

        if (dto.description() != null && !dto.description().isBlank()) {
            session.setDescription(dto.description());
        }

        if (dto.studentIds() != null) {
            populateSessionParticipants(session, session.getWorkshop(), dto.studentIds());
        }

        return sessionRepository.save(session);
    }

    @Transactional
    public void inactivateSession(Long sessionId) {
        WorkshopSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Sessão não encontrada com o id: " + sessionId));
        session.setActive(false);
        sessionRepository.save(session);
    }

    @Transactional
    public WorkshopSession uploadAttendanceList(Long sessionId, MultipartFile file) {
        WorkshopSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Sessão não encontrada com o id: " + sessionId));

        requireSessionPermission(
                session,
                SecurityRoles.REGISTRAR_PRESENCAS,
                "Você só pode subir lista de presença em sessões criadas por você."
        );

        String oldLink = session.getAttendanceListLink();
        String newLink = fileStorageService.uploadAttendanceList(sessionId, file);

        session.setAttendanceListLink(newLink);
        WorkshopSession saved = sessionRepository.save(session);

        fileStorageService.delete(oldLink);
        return saved;
    }

    @Transactional(readOnly = true)
    public String getAttendanceListDownloadUrl(Long sessionId) {
        String link = findSessionAttendanceListLink(sessionId);
        if (!isExternalHttpUrl(link)) {
            return fileStorageService.generateDownloadUrl(link, "lista-presenca-sessao-" + sessionId);
        }

        return link;
    }

    private void requireSessionPermission(WorkshopSession session, String globalPolicy, String deniedMessage) {
        if (SecurityRoles.getAuthenticatedUser() != null
                && !SecurityRoles.hasAnyRole(globalPolicy)) {
            Long currentUserId = SecurityRoles.getCurrentUserId();
            if (currentUserId == null || !currentUserId.equals(session.getCreatedBy())) {
                throw new AccessDeniedException(deniedMessage);
            }
        }
    }

    @Transactional(readOnly = true)
    public FileStorageService.StoredFile readLocalAttendanceList(Long sessionId) {
        String link = findSessionAttendanceListLink(sessionId);
        return fileStorageService.readFile(link)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Arquivo da lista de presença não encontrado para a sessão: " + sessionId));
    }

    private String findSessionAttendanceListLink(Long sessionId) {
        WorkshopSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Sessão não encontrada com o id: " + sessionId));

        String link = session.getAttendanceListLink();
        if (link == null || link.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Lista de presença não encontrada para a sessão: " + sessionId);
        }

        return link.trim();
    }

    private static boolean isExternalHttpUrl(String link) {
        String lower = link.toLowerCase(Locale.ROOT);
        boolean isHttp = lower.startsWith("http://") || lower.startsWith("https://");
        return isHttp && !HTTPS_S3_PATTERN.matcher(link).matches();
    }

    @Transactional
    public void enrollStudent(Long workshopId, Long studentId) {
        Workshop workshop = workshopRepository.findById(workshopId)
                .orElseThrow(() -> new ResourceNotFoundException("Oficina não encontrada com o id: " + workshopId));

        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Estudante não encontrado com o id: " + studentId));

        if (enrollmentRepository.findByStudentIdAndWorkshopId(studentId, workshopId).isPresent()) {
            throw new ConflictException("Estudante já está matriculado nesta oficina.");
        }

        WorkshopEnrollment enrollment = new WorkshopEnrollment();
        enrollment.setStudent(student);
        enrollment.setWorkshop(workshop);
        enrollmentRepository.save(enrollment);
    }

    @Transactional
    public void unenrollStudent(Long workshopId, Long studentId) {
        WorkshopEnrollment enrollment = enrollmentRepository.findByStudentIdAndWorkshopId(studentId, workshopId)
                .orElseThrow(() -> new ResourceNotFoundException("Matrícula não encontrada."));

        enrollmentRepository.delete(enrollment);
    }

    @Transactional
    public void updateSessionPresences(Long sessionId, List<Long> studentIds) {
        WorkshopSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Sessão não encontrada com o id: " + sessionId));

        requireSessionPermission(
                session,
                SecurityRoles.REGISTRAR_PRESENCAS,
                "Você só pode registrar presenças em sessões criadas por você."
        );

        // Limpar presenças existentes (ou atualizar, mas limpar e recriar é mais simples para lista completa)
        session.getParticipants().clear();

        if (studentIds != null) {
            for (Long studentId : studentIds) {
                WorkshopEnrollment enrollment = enrollmentRepository.findByStudentIdAndWorkshopId(studentId, session.getWorkshop().getId())
                        .orElseThrow(() -> new BusinessException("Estudante não está matriculado nesta oficina (id: " + studentId + ")."));

                WorkshopPresence presence = new WorkshopPresence();
                presence.setWorkshopEnrollment(enrollment);
                presence.setWorkshopSession(session);
                session.getParticipants().add(presence);
            }
        }

        sessionRepository.save(session);
    }

    @Transactional
    public Workshop update(Long id, UpdateWorkshopDTO workshop) {
        return workshopRepository.findById(id)
                .map(existing -> {
                    existing.setName(workshop.name());
                    existing.setEnrollmentLimit(workshop.enrollmentLimit());
                    existing.setActive(workshop.active());
                    return workshopRepository.save(existing);
                })
                .orElseThrow(() -> new ResourceNotFoundException("Oficina não encontrada com o id: " + id));
    }

    @Transactional
    public void delete(Long id) {
        workshopRepository.deleteById(id);
    }

    private void populateSessionParticipants(WorkshopSession session, Workshop workshop, List<Long> studentIds) {
        if (session.getParticipants() == null) {
            session.setParticipants(new ArrayList<>());
        } else {
            session.getParticipants().clear();
        }

        if (studentIds == null) {
            return;
        }

        for (Long studentId : studentIds.stream().distinct().toList()) {
            WorkshopEnrollment enrollment = findOrCreateEnrollment(workshop, studentId);
            WorkshopPresence presence = new WorkshopPresence();
            presence.setWorkshopEnrollment(enrollment);
            presence.setWorkshopSession(session);
            session.getParticipants().add(presence);
        }
    }

    private WorkshopEnrollment findOrCreateEnrollment(Workshop workshop, Long studentId) {
        return enrollmentRepository.findByStudentIdAndWorkshopId(studentId, workshop.getId())
                .orElseGet(() -> {
                    Student student = studentRepository.findById(studentId)
                            .orElseThrow(() -> new ResourceNotFoundException("Estudante não encontrado com o id: " + studentId));

                    WorkshopEnrollment newEnrollment = new WorkshopEnrollment();
                    newEnrollment.setStudent(student);
                    newEnrollment.setWorkshop(workshop);
                    return enrollmentRepository.save(newEnrollment);
                });
    }
}
