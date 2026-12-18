package br.ong.sementesamanha.erp.modules.education.application.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3StorageServiceTest {

    private static final String BUCKET = "test-attendance-bucket";

    private static final byte[] PDF_BYTES = "%PDF-1.4\n...".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] JPEG_BYTES = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
    private static final byte[] PNG_BYTES = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};

    @Mock
    private S3Client s3Client;

    @Mock
    private S3Presigner s3Presigner;

    private S3StorageService service;

    @BeforeEach
    void setUp() {
        service = new S3StorageService(s3Client, s3Presigner, BUCKET, "");
    }

    @Test
    void uploadAttendanceList_validPdf_uploadsAndReturnsRelativeKey() {
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", PDF_BYTES);

        String key = service.uploadAttendanceList(42L, file);

        assertTrue(key.startsWith("attendance-lists/sessions/42/"));
        assertTrue(key.endsWith(".pdf"));
        assertFalse(key.startsWith("http"));
        assertFalse(key.startsWith("s3://"));

        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(requestCaptor.capture(), any(RequestBody.class));
        PutObjectRequest captured = requestCaptor.getValue();
        assertEquals(BUCKET, captured.bucket());
        assertEquals(key, captured.key());
        assertEquals("application/pdf", captured.contentType());
        assertEquals("attachment; filename=\"lista-presenca-sessao-42.pdf\"", captured.contentDisposition());
    }

    @Test
    void uploadAttendanceList_validJpeg_uploadsAndReturnsRelativeKey() {
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        MockMultipartFile file = new MockMultipartFile(
                "file", "foto.JPG", "image/jpeg", JPEG_BYTES);

        String key = service.uploadAttendanceList(7L, file);

        assertTrue(key.startsWith("attendance-lists/sessions/7/"));
        assertTrue(key.endsWith(".jpg"));
    }

    @Test
    void uploadAttendanceList_validPngWithCustomEndpoint_returnsRelativeKey() {
        S3StorageService localService = new S3StorageService(
                s3Client, s3Presigner, BUCKET, "http://localhost:4566");
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        MockMultipartFile file = new MockMultipartFile(
                "file", "presenca.png", "image/png", PNG_BYTES);

        String key = localService.uploadAttendanceList(15L, file);

        assertTrue(key.startsWith("attendance-lists/sessions/15/"));
        assertTrue(key.endsWith(".png"));
    }

    @Test
    void uploadAttendanceList_emptyFile_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", new byte[0]);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(s3Client);
    }

    @Test
    void uploadAttendanceList_exceedsMaxSize_throwsBadRequest() {
        byte[] oversized = new byte[(int) S3StorageService.MAX_FILE_SIZE_BYTES + 1];
        System.arraycopy(PDF_BYTES, 0, oversized, 0, PDF_BYTES.length);
        MockMultipartFile file = new MockMultipartFile(
                "file", "huge.pdf", "application/pdf", oversized);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(s3Client);
    }

    @Test
    void uploadAttendanceList_invalidExtension_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "script.exe", "application/octet-stream", PDF_BYTES);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(s3Client);
    }

    @Test
    void uploadAttendanceList_spoofedPdfMagicBytes_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.pdf", "application/pdf", PNG_BYTES);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(s3Client);
    }

    @Test
    void uploadAttendanceList_spoofedJpegMagicBytes_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.jpg", "image/jpeg", PDF_BYTES);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(s3Client);
    }

    @Test
    void uploadAttendanceList_spoofedPngMagicBytes_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.png", "image/png", JPEG_BYTES);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(s3Client);
    }

    @Test
    void uploadAttendanceList_mismatchedMimeType_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "image/png", PDF_BYTES);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(s3Client);
    }

    @Test
    void uploadAttendanceList_unconfigured_throwsServiceUnavailable() {
        S3StorageService unconfigured = new S3StorageService((S3Client) null, null, "", "");
        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", PDF_BYTES);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> unconfigured.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void parseLocation_supportsRelativeKeysAndLegacyS3Uris() {
        Optional<S3StorageService.S3Location> relLoc = service.parseLocation(
                "attendance-lists/sessions/5/abc.pdf");
        assertTrue(relLoc.isPresent());
        assertEquals(BUCKET, relLoc.get().bucket());
        assertEquals("attendance-lists/sessions/5/abc.pdf", relLoc.get().key());

        Optional<S3StorageService.S3Location> httpsLoc = service.parseLocation(
                "https://my-bucket.s3.us-east-1.amazonaws.com/attendance-lists/sessions/1/abc.pdf");
        assertTrue(httpsLoc.isPresent());
        assertEquals("my-bucket", httpsLoc.get().bucket());
        assertEquals("attendance-lists/sessions/1/abc.pdf", httpsLoc.get().key());

        Optional<S3StorageService.S3Location> s3Loc = service.parseLocation(
                "s3://my-bucket/attendance-lists/sessions/1/abc.png");
        assertTrue(s3Loc.isPresent());
        assertEquals("my-bucket", s3Loc.get().bucket());
        assertEquals("attendance-lists/sessions/1/abc.png", s3Loc.get().key());

        assertTrue(service.parseLocation("https://drive.google.com/file/123").isEmpty());
        assertTrue(service.parseLocation("http://example.com/file.pdf").isEmpty());
        assertTrue(service.parseLocation("../etc/passwd").isEmpty());
        assertTrue(service.parseLocation("attendance-lists/../secret.pdf").isEmpty());
    }

    @Test
    void generateDownloadUrl_relativeKey_presignsWithAttachmentDisposition() throws Exception {
        PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
        when(presigned.url()).thenReturn(URI.create("https://test-attendance-bucket.s3.us-east-1.amazonaws.com/presigned").toURL());
        when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(presigned);

        String url = service.generateDownloadUrl("attendance-lists/sessions/5/uuid.pdf", "lista-presenca-sessao-5");

        assertEquals("https://test-attendance-bucket.s3.us-east-1.amazonaws.com/presigned", url);

        ArgumentCaptor<GetObjectPresignRequest> captor = ArgumentCaptor.forClass(GetObjectPresignRequest.class);
        verify(s3Presigner).presignGetObject(captor.capture());
        GetObjectPresignRequest presignReq = captor.getValue();
        assertEquals(Duration.ofMinutes(5), presignReq.signatureDuration());
        assertEquals(BUCKET, presignReq.getObjectRequest().bucket());
        assertEquals("attendance-lists/sessions/5/uuid.pdf", presignReq.getObjectRequest().key());
        assertEquals("attachment; filename=\"lista-presenca-sessao-5.pdf\"",
                presignReq.getObjectRequest().responseContentDisposition());
    }

    @Test
    void generateDownloadUrl_legacyS3Uri_presignsCorrectly() throws Exception {
        PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
        when(presigned.url()).thenReturn(URI.create("https://legacy-bucket.s3.amazonaws.com/presigned").toURL());
        when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(presigned);

        String url = service.generateDownloadUrl("s3://legacy-bucket/attendance-lists/sessions/5/photo.jpg", "lista-presenca-sessao-5");

        assertEquals("https://legacy-bucket.s3.amazonaws.com/presigned", url);

        ArgumentCaptor<GetObjectPresignRequest> captor = ArgumentCaptor.forClass(GetObjectPresignRequest.class);
        verify(s3Presigner).presignGetObject(captor.capture());
        assertEquals("legacy-bucket", captor.getValue().getObjectRequest().bucket());
        assertEquals("attendance-lists/sessions/5/photo.jpg", captor.getValue().getObjectRequest().key());
        assertEquals("attachment; filename=\"lista-presenca-sessao-5.jpg\"",
                captor.getValue().getObjectRequest().responseContentDisposition());
    }

    @Test
    void generateDownloadUrl_invalidReference_throwsBadRequest() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.generateDownloadUrl("https://drive.google.com/file/123", "lista-presenca-sessao-5"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(s3Presigner);
    }

    @Test
    void generateDownloadUrl_unconfiguredPresigner_throwsServiceUnavailable() {
        S3StorageService unconfigured = new S3StorageService(s3Client, null, BUCKET, "");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> unconfigured.generateDownloadUrl("attendance-lists/sessions/5/uuid.pdf", "lista-presenca-sessao-5"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void delete_relativeKey_callsDeleteObject() {
        service.delete("attendance-lists/sessions/5/old.pdf");

        ArgumentCaptor<DeleteObjectRequest> captor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(captor.capture());
        assertEquals(BUCKET, captor.getValue().bucket());
        assertEquals("attendance-lists/sessions/5/old.pdf", captor.getValue().key());
    }

    @Test
    void delete_validS3Link_callsDeleteObject() {
        service.delete("s3://test-attendance-bucket/attendance-lists/sessions/5/old.pdf");

        ArgumentCaptor<DeleteObjectRequest> captor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(captor.capture());
        assertEquals("test-attendance-bucket", captor.getValue().bucket());
        assertEquals("attendance-lists/sessions/5/old.pdf", captor.getValue().key());
    }

    @Test
    void delete_nonS3Link_doesNothing() {
        service.delete("https://drive.google.com/file/d/123");
        verifyNoInteractions(s3Client);
    }

    @Test
    void delete_whenS3Fails_swallowsException() {
        doThrow(new RuntimeException("S3 down")).when(s3Client).deleteObject(any(DeleteObjectRequest.class));

        assertDoesNotThrow(() -> service.delete("s3://test-attendance-bucket/attendance-lists/sessions/5/old.pdf"));
    }
}
