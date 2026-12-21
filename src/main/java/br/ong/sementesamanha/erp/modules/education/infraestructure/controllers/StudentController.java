package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.CreateStudentDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.StudentAttendedSessionDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.StudentDetailsResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.StudentPreviewResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.StudentWorkshopDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.UpdateStudentDTO;
import br.ong.sementesamanha.erp.modules.education.application.services.StudentService;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Student;
import br.ong.sementesamanha.erp.modules.education.domain.filters.StudentFilter;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/students")
class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping("/preview")
    @PreAuthorize("hasRole('VISUALIZAR_ALUNOS')")
    public PagedResponseDTO<StudentPreviewResponseDTO> getStudentsPreview(
            @ModelAttribute StudentFilter filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return studentService.getStudentsPreview(filter, PagedResponseDTO.toPageRequest(page, size));
    }

    @GetMapping("/{id}/details")
    @PreAuthorize("hasRole('VISUALIZAR_ALUNOS')")
    public ResponseEntity<StudentDetailsResponseDTO> getStudentDetails(@PathVariable Long id) {
        return studentService.getStudentDetails(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/workshops")
    @PreAuthorize("hasRole('VISUALIZAR_ALUNOS')")
    public PagedResponseDTO<StudentWorkshopDTO> getStudentWorkshops(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size
    ) {
        return studentService.getStudentWorkshops(id, PagedResponseDTO.toPageRequest(page, size));
    }

    @GetMapping("/{id}/attended-sessions")
    @PreAuthorize("hasRole('VISUALIZAR_ALUNOS')")
    public PagedResponseDTO<StudentAttendedSessionDTO> getStudentAttendedSessions(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size
    ) {
        return studentService.getStudentAttendedSessions(id, PagedResponseDTO.toPageRequest(page, size));
    }

    @PostMapping
    @PreAuthorize("hasRole('CRIAR_ALUNOS')")
    public ResponseEntity<Void> create(@RequestBody CreateStudentDTO dto) {
        Student created = studentService.create(dto);
        return ResponseEntity.created(URI.create("/students/" + created.getId())).build();
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('EDITAR_ALUNOS')")
    public ResponseEntity<Void> update(@PathVariable Long id, @RequestBody UpdateStudentDTO dto) {
        studentService.update(id, dto);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/inactivate")
    @PreAuthorize("hasRole('INATIVAR_ALUNOS')")
    public ResponseEntity<Void> inactivate(@PathVariable Long id) {
        studentService.inactivate(id);
        return ResponseEntity.noContent().build();
    }
}
