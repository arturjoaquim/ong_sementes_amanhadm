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
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3StorageServiceTest {

    private static final String BUCKET = "test-attendance-bucket";
    private static final String REGION = "us-east-1";

    private static final byte[] PDF_BYTES = "%PDF-1.4\n...".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] JPEG_BYTES = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
    private static final byte[] PNG_BYTES = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};

    @Mock
    private S3Client s3Client;

    private S3StorageService service;

    @BeforeEach
    void setUp() {
        service = new S3StorageService(s3Client, BUCKET, REGION, "");
    }

    @Test
    void uploadAttendanceList_validPdf_uploadsAndReturnsHttpsUrl() {
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", PDF_BYTES);

        String url = service.uploadAttendanceList(42L, file);

        assertTrue(url.startsWith("https://test-attendance-bucket.s3.us-east-1.amazonaws.com/attendance-lists/sessions/42/"));
        assertTrue(url.endsWith(".pdf"));

        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(requestCaptor.capture(), any(RequestBody.class));
        PutObjectRequest captured = requestCaptor.getValue();
        assertEquals(BUCKET, captured.bucket());
        assertEquals("application/pdf", captured.contentType());
        assertEquals("attachment; filename=\"lista-presenca-sessao-42.pdf\"", captured.contentDisposition());
    }

    @Test
    void uploadAttendanceList_validJpeg_uploadsSuccessfully() {
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        MockMultipartFile file = new MockMultipartFile(
                "file", "foto.JPG", "image/jpeg", JPEG_BYTES);

        String url = service.uploadAttendanceList(7L, file);

        assertTrue(url.startsWith("https://test-attendance-bucket.s3.us-east-1.amazonaws.com/attendance-lists/sessions/7/"));
        assertTrue(url.endsWith(".jpg"));
    }

    @Test
    void uploadAttendanceList_validPngWithCustomEndpoint_returnsS3Uri() {
        S3StorageService localService = new S3StorageService(
                s3Client, BUCKET, REGION, "http://localhost:4566");
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        MockMultipartFile file = new MockMultipartFile(
                "file", "presenca.png", "image/png", PNG_BYTES);

        String url = localService.uploadAttendanceList(15L, file);

        assertTrue(url.startsWith("s3://test-attendance-bucket/attendance-lists/sessions/15/"));
        assertTrue(url.endsWith(".png"));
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
    void uploadAttendanceList_spoofedMagicBytes_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.pdf", "application/pdf", PNG_BYTES);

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
        S3StorageService unconfigured = new S3StorageService((S3Client) null, "", REGION, "");
        MockMultipartFile file = new MockMultipartFile(
                "file", "lista.pdf", "application/pdf", PDF_BYTES);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> unconfigured.uploadAttendanceList(1L, file));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void parseS3Link_supportsHttpsAndS3Uris() {
        Optional<S3StorageService.S3Location> httpsLoc = service.parseS3Link(
                "https://my-bucket.s3.us-east-1.amazonaws.com/attendance-lists/sessions/1/abc.pdf");
        assertTrue(httpsLoc.isPresent());
        assertEquals("my-bucket", httpsLoc.get().bucket());
        assertEquals("attendance-lists/sessions/1/abc.pdf", httpsLoc.get().key());

        Optional<S3StorageService.S3Location> s3Loc = service.parseS3Link(
                "s3://my-bucket/attendance-lists/sessions/1/abc.png");
        assertTrue(s3Loc.isPresent());
        assertEquals("my-bucket", s3Loc.get().bucket());
        assertEquals("attendance-lists/sessions/1/abc.png", s3Loc.get().key());

        assertTrue(service.parseS3Link("https://drive.google.com/file/123").isEmpty());
    }

    @Test
    void download_validHttpsLink_returnsBytesAndMetadata() {
        GetObjectResponse s3Response = GetObjectResponse.builder()
                .contentType("application/pdf")
                .build();
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(s3Response, PDF_BYTES));

        S3StorageService.DownloadedFile downloaded = service.download(
                "https://test-attendance-bucket.s3.us-east-1.amazonaws.com/attendance-lists/sessions/5/uuid.pdf");

        assertArrayEquals(PDF_BYTES, downloaded.content());
        assertEquals("application/pdf", downloaded.contentType());
        assertEquals("pdf", downloaded.extension());
        assertEquals("uuid.pdf", downloaded.filename());
    }

    @Test
    void download_missingKey_throwsNotFound() {
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("not found").build());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.download("s3://test-attendance-bucket/attendance-lists/sessions/5/missing.pdf"));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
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
