package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.*;
import br.ong.sementesamanha.erp.modules.education.application.services.FileStorageService;
import br.ong.sementesamanha.erp.modules.education.application.services.WorkshopService;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Workshop;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopSession;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.WorkshopMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<List<WorkshopPreviewResponseDTO>> getAllPreviews() {
        return ResponseEntity.ok(service.getAllPreviews());
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkshopDetailsResponseDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.findById(id));
    }

    @PostMapping
    public ResponseEntity<WorkshopDetailsResponseDTO> create(@RequestBody CreateWorkshopDTO workshop) {
        Workshop created = service.create(workshop);
        return ResponseEntity.created(URI.create("/workshops/" + created.getId())).body(mapper.toDetails(created));
    }

    @PostMapping("/sessions")
    public ResponseEntity<WorkshopSessionResponseDTO> createSession(@RequestBody CreateWorkshopSessionDTO session) {
        WorkshopSession created = service.createSession(session);
        return ResponseEntity.created(URI.create("/workshops/sessions/" + created.getId())).body(mapper.toSessionResponseDTO(created));
    }

    @PatchMapping("/sessions/{sessionId}")
    public ResponseEntity<WorkshopSessionResponseDTO> updateSession(
            @PathVariable Long sessionId,
            @RequestBody UpdateWorkshopSessionDTO dto) {
        WorkshopSession updated = service.updateSession(sessionId, dto);
        return ResponseEntity.ok(mapper.toSessionResponseDTO(updated));
    }

    @PostMapping(value = "/sessions/{sessionId}/attendance-list", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<WorkshopSessionResponseDTO> uploadAttendanceList(
            @PathVariable Long sessionId,
            @RequestParam("file") MultipartFile file) {
        WorkshopSession updated = service.uploadAttendanceList(sessionId, file);
        return ResponseEntity.ok(mapper.toSessionResponseDTO(updated));
    }

    @GetMapping("/sessions/{sessionId}/attendance-list")
    public ResponseEntity<byte[]> downloadAttendanceList(@PathVariable Long sessionId) {
        FileStorageService.StoredFile downloaded = service.downloadAttendanceList(sessionId);
        String filename = String.format("lista-presenca-sessao-%d.%s", sessionId, downloaded.extension());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(downloaded.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(downloaded.content());
    }

    @PostMapping("/{workshopId}/enrollments")
    public ResponseEntity<Void> enrollStudent(@PathVariable Long workshopId, @RequestBody EnrollStudentDTO dto) {
        service.enrollStudent(workshopId, dto.studentId());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{workshopId}/enrollments/{studentId}")
    public ResponseEntity<Void> unenrollStudent(@PathVariable Long workshopId, @PathVariable Long studentId) {
        service.unenrollStudent(workshopId, studentId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/sessions/{sessionId}/presences")
    public ResponseEntity<Void> updateSessionPresences(@PathVariable Long sessionId, @RequestBody UpdatePresencesDTO dto) {
        service.updateSessionPresences(sessionId, dto.studentIds());
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/{id}")
    public ResponseEntity<WorkshopDetailsResponseDTO> update(@PathVariable Long id, @RequestBody UpdateWorkshopDTO workshop) {
        Workshop updated = service.update(id, workshop);
        return ResponseEntity.ok(mapper.toDetails(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
