package br.ong.sementesamanha.erp.modules.education.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.UpdateWorkshopSessionDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.workshop.WorkshopSessionResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.services.FileStorageService;
import br.ong.sementesamanha.erp.modules.education.application.services.WorkshopService;
import br.ong.sementesamanha.erp.modules.education.domain.entities.WorkshopSession;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.WorkshopMapper;
import br.ong.sementesamanha.erp.shared.exceptions.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class WorkshopControllerTest {

    @Mock
    private WorkshopService workshopService;

    @Mock
    private WorkshopMapper workshopMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        WorkshopController controller = new WorkshopController(workshopService, workshopMapper);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void updateSession_returnsUpdatedSessionDto() throws Exception {
        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        WorkshopSessionResponseDTO dto = new WorkshopSessionResponseDTO(
                5L, "Updated desc", null, 1L, "Educator", 10L, "Workshop", 2, 1L);

        when(workshopService.updateSession(eq(5L), any(UpdateWorkshopSessionDTO.class))).thenReturn(session);
        when(workshopMapper.toSessionResponseDTO(session)).thenReturn(dto);

        mockMvc.perform(patch("/workshops/sessions/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Updated desc\",\"studentIds\":[1,2]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.description").value("Updated desc"))
                .andExpect(jsonPath("$.participantsCount").value(2));
    }

    @Test
    void uploadAttendanceList_returnsUpdatedSessionDto() throws Exception {
        WorkshopSession session = new WorkshopSession();
        session.setId(5L);
        String relativeKey = "attendance-lists/sessions/5/uuid.pdf";
        WorkshopSessionResponseDTO dto = new WorkshopSessionResponseDTO(
                5L, "Desc", relativeKey, 1L, "Educator", 10L, "Workshop", 1, 1L);

        when(workshopService.uploadAttendanceList(eq(5L), any())).thenReturn(session);
        when(workshopMapper.toSessionResponseDTO(session)).thenReturn(dto);

        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.US_ASCII));

        mockMvc.perform(multipart("/workshops/sessions/5/attendance-list").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.attendanceListLink").value(relativeKey));
    }

    @Test
    void downloadAttendanceList_returnsPresignedUrlDto() throws Exception {
        String presignedUrl = "https://bucket.s3.us-east-1.amazonaws.com/attendance-lists/sessions/5/uuid.pdf?X-Amz-Signature=abc";
        when(workshopService.getAttendanceListDownloadUrl(5L)).thenReturn(presignedUrl);

        mockMvc.perform(get("/workshops/sessions/5/attendance-list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value(presignedUrl));
    }

    @Test
    void downloadAttendanceList_whenMissing_returns404() throws Exception {
        when(workshopService.getAttendanceListDownloadUrl(5L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Lista de presença não encontrada para a sessão: 5"));

        mockMvc.perform(get("/workshops/sessions/5/attendance-list"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Lista de presença não encontrada para a sessão: 5"));
    }

    @Test
    void downloadLocalAttendanceListFile_returnsFileWithSecurityHeaders() throws Exception {
        byte[] pdfBytes = "%PDF-1.4\ncontent".getBytes(StandardCharsets.US_ASCII);
        FileStorageService.StoredFile storedFile = new FileStorageService.StoredFile(
                pdfBytes, "application/pdf", "pdf", "uuid.pdf");

        when(workshopService.readLocalAttendanceList(5L)).thenReturn(storedFile);

        mockMvc.perform(get("/workshops/sessions/5/attendance-list/file"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"lista-presenca-sessao-5.pdf\""))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(pdfBytes));
    }

    @Test
    void downloadLocalAttendanceListFile_whenMissing_returns404() throws Exception {
        when(workshopService.readLocalAttendanceList(5L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Arquivo da lista de presença não encontrado para a sessão: 5"));

        mockMvc.perform(get("/workshops/sessions/5/attendance-list/file"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Arquivo da lista de presença não encontrado para a sessão: 5"));
    }
}
