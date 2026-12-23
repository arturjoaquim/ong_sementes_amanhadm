package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.*;
import br.ong.sementesamanha.erp.modules.education.application.services.FileStorageService;
import br.ong.sementesamanha.erp.modules.education.application.services.WorkshopService;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Workshop;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopSession;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.WorkshopMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/workshops")
public class WorkshopController {

    private final WorkshopService service;
    private final WorkshopMapper mapper;

    public WorkshopController(WorkshopService service, WorkshopMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @GetMapping("/preview")
    @PreAuthorize("hasRole('VISUALIZAR_OFICINAS')")
    public ResponseEntity<PagedResponseDTO<WorkshopPreviewResponseDTO>> getAllPreviews(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(service.getAllPreviews(search, PagedResponseDTO.toPageRequest(page, size)));
    }

    @GetMapping("/{id}/sessions")
    @PreAuthorize("hasRole('VISUALIZAR_OFICINAS')")
    public ResponseEntity<PagedResponseDTO<WorkshopSessionDTO>> getSessions(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(service.getWorkshopSessions(id, PagedResponseDTO.toPageRequest(page, size)));
    }

    @GetMapping("/{id}/enrollments")
    @PreAuthorize("hasRole('VISUALIZAR_OFICINAS')")
    public ResponseEntity<PagedResponseDTO<WorkshopParticipantResponseDTO>> getEnrollments(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(service.getWorkshopEnrollments(id, PagedResponseDTO.toPageRequest(page, size)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('VISUALIZAR_OFICINAS')")
    public ResponseEntity<WorkshopDetailsResponseDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.findById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('GERENCIAR_OFICINAS')")
    public ResponseEntity<WorkshopDetailsResponseDTO> create(@RequestBody CreateWorkshopDTO workshop) {
        Workshop created = service.create(workshop);
        return ResponseEntity.created(URI.create("/workshops/" + created.getId())).body(mapper.toDetails(created));
    }

    @PostMapping("/sessions")
    @PreAuthorize("hasAnyRole('GERENCIAR_OFICINAS', 'CRIAR_E_EDITAR_SESSOES_PROPRIAS')")
    public ResponseEntity<WorkshopSessionResponseDTO> createSession(@RequestBody CreateWorkshopSessionDTO session) {
        WorkshopSession created = service.createSession(session);
        return ResponseEntity.created(URI.create("/workshops/sessions/" + created.getId())).body(mapper.toSessionResponseDTO(created));
    }

    @PatchMapping("/sessions/{sessionId}")
    @PreAuthorize("hasAnyRole('GERENCIAR_OFICINAS', 'CRIAR_E_EDITAR_SESSOES_PROPRIAS')")
    public ResponseEntity<WorkshopSessionResponseDTO> updateSession(
            @PathVariable Long sessionId,
            @RequestBody UpdateWorkshopSessionDTO dto) {
        WorkshopSession updated = service.updateSession(sessionId, dto);
        return ResponseEntity.ok(mapper.toSessionResponseDTO(updated));
    }

    @PatchMapping("/sessions/{sessionId}/inactivate")
    @PreAuthorize("hasRole('INATIVAR_SESSOES')")
    public ResponseEntity<Void> inactivateSession(@PathVariable Long sessionId) {
        service.inactivateSession(sessionId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/sessions/{sessionId}/attendance-list", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('REGISTRAR_PRESENCAS', 'REGISTRAR_PRESENCAS_SESSOES_PROPRIAS')")
    public ResponseEntity<WorkshopSessionResponseDTO> uploadAttendanceList(
            @PathVariable Long sessionId,
            @RequestParam("file") MultipartFile file) {
        WorkshopSession updated = service.uploadAttendanceList(sessionId, file);
        return ResponseEntity.ok(mapper.toSessionResponseDTO(updated));
    }

    @GetMapping("/sessions/{sessionId}/attendance-list")
    @PreAuthorize("hasRole('VISUALIZAR_OFICINAS')")
    public ResponseEntity<AttendanceListDownloadDTO> downloadAttendanceList(@PathVariable Long sessionId) {
        String url = service.getAttendanceListDownloadUrl(sessionId);
        return ResponseEntity.ok(new AttendanceListDownloadDTO(url));
    }

    @GetMapping("/sessions/{sessionId}/attendance-list/file")
    @PreAuthorize("hasRole('VISUALIZAR_OFICINAS')")
    public ResponseEntity<byte[]> downloadLocalAttendanceListFile(@PathVariable Long sessionId) {
        FileStorageService.StoredFile storedFile = service.readLocalAttendanceList(sessionId);
        String extSuffix = (storedFile.extension() != null && !storedFile.extension().isBlank())
                ? "." + storedFile.extension()
                : "";
        String filename = "lista-presenca-sessao-" + sessionId + extSuffix;

        MediaType mediaType = (storedFile.contentType() != null && !storedFile.contentType().isBlank())
                ? MediaType.parseMediaType(storedFile.contentType())
                : MediaType.APPLICATION_OCTET_STREAM;

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(storedFile.content());
    }

    @PostMapping("/{workshopId}/enrollments")
    @PreAuthorize("hasRole('MATRICULAR_OFICINAS')")
    public ResponseEntity<Void> enrollStudent(@PathVariable Long workshopId, @RequestBody EnrollStudentDTO dto) {
        service.enrollStudent(workshopId, dto.studentId());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{workshopId}/enrollments/{studentId}")
    @PreAuthorize("hasRole('MATRICULAR_OFICINAS')")
    public ResponseEntity<Void> unenrollStudent(@PathVariable Long workshopId, @PathVariable Long studentId) {
        service.unenrollStudent(workshopId, studentId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/sessions/{sessionId}/presences")
    @PreAuthorize("hasAnyRole('REGISTRAR_PRESENCAS', 'REGISTRAR_PRESENCAS_SESSOES_PROPRIAS')")
    public ResponseEntity<Void> updateSessionPresences(@PathVariable Long sessionId, @RequestBody UpdatePresencesDTO dto) {
        service.updateSessionPresences(sessionId, dto.studentIds());
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('GERENCIAR_OFICINAS')")
    public ResponseEntity<WorkshopDetailsResponseDTO> update(@PathVariable Long id, @RequestBody UpdateWorkshopDTO workshop) {
        Workshop updated = service.update(id, workshop);
        return ResponseEntity.ok(mapper.toDetails(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('INATIVAR_OFICINAS')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
