package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.UpdateWorkshopSessionDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Student;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Workshop;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopEnrollment;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopSession;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.WorkshopMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.EmployeeRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopEnrollmentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.WorkshopSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkshopServiceTest {

    @Mock private WorkshopRepository workshopRepository;
    @Mock private WorkshopSessionRepository sessionRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private StudentRepository studentRepository;
    @Mock private WorkshopEnrollmentRepository enrollmentRepository;
    @Mock private WorkshopMapper workshopMapper;
    @Mock private FileStorageService fileStorageService;

    private WorkshopService service;

    @BeforeEach
    void setUp() {
        service = new WorkshopService(
                workshopRepository,
                sessionRepository,
                employeeRepository,
                studentRepository,
                enrollmentRepository,
                workshopMapper,
                fileStorageService
        );
    }

    @Test
    void updateSession_updatesDescriptionAndParticipants_creatingEnrollmentIfNeeded() {
        Workshop workshop = new Workshop();
        workshop.setId(10L);

        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setWorkshop(workshop);
        session.setDescription("Old description");
        session.setParticipants(new ArrayList<>());

        Student student1 = new Student();
        student1.setId(100L);
        WorkshopEnrollment existingEnrollment = new WorkshopEnrollment();
        existingEnrollment.setId(1L);
        existingEnrollment.setStudent(student1);
        existingEnrollment.setWorkshop(workshop);

        Student student2 = new Student();
        student2.setId(200L);
        WorkshopEnrollment newEnrollment = new WorkshopEnrollment();
        newEnrollment.setId(2L);
        newEnrollment.setStudent(student2);
        newEnrollment.setWorkshop(workshop);

        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));
        when(enrollmentRepository.findByStudentIdAndWorkshopId(100L, 10L))
                .thenReturn(Optional.of(existingEnrollment));
        when(enrollmentRepository.findByStudentIdAndWorkshopId(200L, 10L))
                .thenReturn(Optional.empty());
        when(studentRepository.findById(200L)).thenReturn(Optional.of(student2));
        when(enrollmentRepository.save(any(WorkshopEnrollment.class))).thenReturn(newEnrollment);
        when(sessionRepository.save(any(WorkshopSession.class))).thenAnswer(inv -> inv.getArgument(0));

        WorkshopSession updated = service.updateSession(5L,
                new UpdateWorkshopSessionDTO("New description", List.of(100L, 200L)));

        assertEquals("New description", updated.getDescription());
        assertEquals(2, updated.getParticipants().size());
        verify(enrollmentRepository).save(any(WorkshopEnrollment.class));
        verify(sessionRepository).save(session);
    }

    @Test
    void updateSession_notFound_throwsNotFound() {
        when(sessionRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.updateSession(99L, new UpdateWorkshopSessionDTO("Desc", null)));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void uploadAttendanceList_uploadsSavesAndDeletesOldLink() {
        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setAttendanceListLink("attendance-lists/sessions/5/old.pdf");

        MockMultipartFile file = new MockMultipartFile("file", "lista.pdf", "application/pdf", new byte[]{1, 2, 3});
        String newKey = "attendance-lists/sessions/5/new.pdf";

        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));
        when(fileStorageService.uploadAttendanceList(5L, file)).thenReturn(newKey);
        when(sessionRepository.save(any(WorkshopSession.class))).thenAnswer(inv -> inv.getArgument(0));

        WorkshopSession saved = service.uploadAttendanceList(5L, file);

        assertEquals(newKey, saved.getAttendanceListLink());
        verify(sessionRepository).save(session);
        verify(fileStorageService).delete("attendance-lists/sessions/5/old.pdf");
    }

    @Test
    void getAttendanceListDownloadUrl_relativeKey_delegatesToFileStorageService() {
        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setAttendanceListLink("attendance-lists/sessions/5/file.pdf");

        String presignedUrl = "https://bucket.s3.us-east-1.amazonaws.com/attendance-lists/sessions/5/file.pdf?X-Amz-Signature=123";
        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));
        when(fileStorageService.generateDownloadUrl("attendance-lists/sessions/5/file.pdf", "lista-presenca-sessao-5"))
                .thenReturn(presignedUrl);

        String actual = service.getAttendanceListDownloadUrl(5L);

        assertEquals(presignedUrl, actual);
    }

    @Test
    void getAttendanceListDownloadUrl_legacyS3HttpsUrl_delegatesToFileStorageService() {
        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        String legacyS3Url = "https://bucket.s3.us-east-1.amazonaws.com/attendance-lists/sessions/5/file.pdf";
        session.setAttendanceListLink(legacyS3Url);

        String presignedUrl = "https://bucket.s3.us-east-1.amazonaws.com/attendance-lists/sessions/5/file.pdf?X-Amz-Signature=123";
        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));
        when(fileStorageService.generateDownloadUrl(legacyS3Url, "lista-presenca-sessao-5"))
                .thenReturn(presignedUrl);

        String actual = service.getAttendanceListDownloadUrl(5L);

        assertEquals(presignedUrl, actual);
    }

    @Test
    void getAttendanceListDownloadUrl_externalNonS3Url_returnsDirectly() {
        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        String externalUrl = "https://drive.google.com/file/d/abc/view";
        session.setAttendanceListLink(externalUrl);

        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));

        String actual = service.getAttendanceListDownloadUrl(5L);

        assertEquals(externalUrl, actual);
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void getAttendanceListDownloadUrl_noLink_throwsNotFound() {
        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setAttendanceListLink(null);

        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.getAttendanceListDownloadUrl(5L));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void readLocalAttendanceList_existingFile_returnsStoredFile() {
        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setAttendanceListLink("attendance-lists/sessions/5/file.pdf");

        FileStorageService.StoredFile storedFile = new FileStorageService.StoredFile(
                new byte[]{1, 2, 3}, "application/pdf", "pdf", "file.pdf");

        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));
        when(fileStorageService.readFile("attendance-lists/sessions/5/file.pdf"))
                .thenReturn(Optional.of(storedFile));

        FileStorageService.StoredFile actual = service.readLocalAttendanceList(5L);

        assertEquals(storedFile, actual);
    }

    @Test
    void readLocalAttendanceList_whenStorageReturnsEmpty_throwsNotFound() {
        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        session.setAttendanceListLink("attendance-lists/sessions/5/file.pdf");

        when(sessionRepository.findById(5L)).thenReturn(Optional.of(session));
        when(fileStorageService.readFile("attendance-lists/sessions/5/file.pdf"))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.readLocalAttendanceList(5L));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }
}
