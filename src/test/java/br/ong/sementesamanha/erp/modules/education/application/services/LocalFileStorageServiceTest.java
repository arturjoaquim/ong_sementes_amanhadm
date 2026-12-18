package br.ong.sementesamanha.erp.modules.education.application.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LocalFileStorageServiceTest {

    private static final byte[] PDF_BYTES = "%PDF-1.4\n...".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] JPEG_BYTES = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
    private static final byte[] PNG_BYTES = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};

    @TempDir
    Path tempDir;

    private LocalFileStorageService service;

    @BeforeEach
    void setUp() {
        service = new LocalFileStorageService(tempDir.toString());
    }

    @Test
    void uploadAttendanceList_validPdf_storesOnDiskAndReturnsRelativeKey() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", PDF_BYTES);

        String key = service.uploadAttendanceList(42L, file);

        assertTrue(key.startsWith("attendance-lists/sessions/42/"));
        assertTrue(key.endsWith(".pdf"));

        Path storedPath = tempDir.resolve(key);
        assertTrue(Files.isRegularFile(storedPath));
        assertArrayEquals(PDF_BYTES, Files.readAllBytes(storedPath));
    }

    @Test
    void uploadAttendanceList_validJpeg_storesOnDiskAndReturnsRelativeKey() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "foto.JPG", "image/jpeg", JPEG_BYTES);

        String key = service.uploadAttendanceList(7L, file);

        assertTrue(key.startsWith("attendance-lists/sessions/7/"));
        assertTrue(key.endsWith(".jpg"));

        Path storedPath = tempDir.resolve(key);
        assertTrue(Files.isRegularFile(storedPath));
        assertArrayEquals(JPEG_BYTES, Files.readAllBytes(storedPath));
    }

    @Test
    void uploadAttendanceList_validPng_storesOnDiskAndReturnsRelativeKey() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "presenca.png", "image/png", PNG_BYTES);

        String key = service.uploadAttendanceList(15L, file);

        assertTrue(key.startsWith("attendance-lists/sessions/15/"));
        assertTrue(key.endsWith(".png"));

        Path storedPath = tempDir.resolve(key);
        assertTrue(Files.isRegularFile(storedPath));
        assertArrayEquals(PNG_BYTES, Files.readAllBytes(storedPath));
    }

    @Test
    void uploadAttendanceList_spoofedMagicBytes_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.pdf", "application/pdf", PNG_BYTES);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void uploadAttendanceList_emptyFile_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", new byte[0]);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void uploadAttendanceList_exceedsMaxSize_throwsBadRequest() {
        byte[] oversized = new byte[(int) AttendanceFileValidator.MAX_FILE_SIZE_BYTES + 1];
        System.arraycopy(PDF_BYTES, 0, oversized, 0, PDF_BYTES.length);
        MockMultipartFile file = new MockMultipartFile(
                "file", "huge.pdf", "application/pdf", oversized);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void generateDownloadUrl_existingFile_returnsRelativeBackendEndpoint() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", PDF_BYTES);
        String key = service.uploadAttendanceList(42L, file);

        String url = service.generateDownloadUrl(key, "lista-presenca-sessao-42");

        assertEquals("/workshops/sessions/42/attendance-list/file", url);
    }

    @Test
    void generateDownloadUrl_missingFile_throwsNotFound() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.generateDownloadUrl("attendance-lists/sessions/42/missing.pdf", "lista-presenca-sessao-42"));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void generateDownloadUrl_pathTraversal_throwsBadRequest() {
        ResponseStatusException ex1 = assertThrows(ResponseStatusException.class,
                () -> service.generateDownloadUrl("../etc/passwd", "lista-presenca-sessao-42"));
        assertEquals(HttpStatus.BAD_REQUEST, ex1.getStatusCode());

        ResponseStatusException ex2 = assertThrows(ResponseStatusException.class,
                () -> service.generateDownloadUrl("attendance-lists/../../secret.pdf", "lista-presenca-sessao-42"));
        assertEquals(HttpStatus.BAD_REQUEST, ex2.getStatusCode());

        ResponseStatusException ex3 = assertThrows(ResponseStatusException.class,
                () -> service.generateDownloadUrl("/etc/passwd", "lista-presenca-sessao-42"));
        assertEquals(HttpStatus.BAD_REQUEST, ex3.getStatusCode());
    }

    @Test
    void readFile_existingFile_returnsStoredFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", PDF_BYTES);
        String key = service.uploadAttendanceList(42L, file);

        Optional<FileStorageService.StoredFile> result = service.readFile(key);

        assertTrue(result.isPresent());
        FileStorageService.StoredFile stored = result.get();
        assertArrayEquals(PDF_BYTES, stored.content());
        assertEquals("application/pdf", stored.contentType());
        assertEquals("pdf", stored.extension());
        assertTrue(stored.filename().endsWith(".pdf"));
    }

    @Test
    void readFile_missingFile_throwsNotFound() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.readFile("attendance-lists/sessions/42/missing.pdf"));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void readFile_pathTraversal_throwsBadRequest() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.readFile("attendance-lists/../../secret.pdf"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void delete_existingFile_removesFromDisk() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", PDF_BYTES);
        String key = service.uploadAttendanceList(42L, file);
        Path storedPath = tempDir.resolve(key);
        assertTrue(Files.exists(storedPath));

        service.delete(key);

        assertFalse(Files.exists(storedPath));
    }

    @Test
    void delete_externalOrTraversalReferences_doesNotThrowOrDeleteOutsideBaseDir() throws Exception {
        Path outsideFile = tempDir.getParent().resolve("outside-should-stay.txt");
        Files.writeString(outsideFile, "keep");
        try {
            assertDoesNotThrow(() -> service.delete("s3://bucket/attendance-lists/sessions/1/file.pdf"));
            assertDoesNotThrow(() -> service.delete("https://drive.google.com/file/123"));
            assertDoesNotThrow(() -> service.delete("../outside-should-stay.txt"));
            assertTrue(Files.exists(outsideFile));
        } finally {
            Files.deleteIfExists(outsideFile);
        }
    }
}
