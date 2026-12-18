package br.ong.sementesamanha.erp.modules.education.application.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.IOException;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class S3StorageService implements FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;
    private static final Duration PRESIGNED_URL_DURATION = Duration.ofMinutes(5);

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");

    private static final Map<String, String> EXTENSION_TO_MIME = Map.of(
            "pdf", "application/pdf",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png"
    );

    private static final Map<String, byte[]> MIME_TO_MAGIC_BYTES = Map.of(
            "application/pdf", new byte[]{0x25, 0x50, 0x44, 0x46, 0x2D},
            "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF},
            "image/png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}
    );

    private static final Pattern S3_URI_PATTERN =
            Pattern.compile("^s3://([^/]+)/(.+)$");
    private static final Pattern HTTPS_S3_PATTERN =
            Pattern.compile("^https://([^.]+)\\.s3(?:\\.[^.]+)?\\.amazonaws\\.com/(.+)$");

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final String bucket;
    private final String endpoint;

    @Autowired
    public S3StorageService(
            ObjectProvider<S3Client> s3ClientProvider,
            ObjectProvider<S3Presigner> s3PresignerProvider,
            @Value("${app.s3.attendance-bucket:}") String bucket,
            @Value("${app.s3.endpoint:}") String endpoint) {
        this(s3ClientProvider.getIfAvailable(), s3PresignerProvider.getIfAvailable(), bucket, endpoint);
    }

    public S3StorageService(S3Client s3Client, S3Presigner s3Presigner, String bucket, String endpoint) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.bucket = bucket != null ? bucket.trim() : "";
        this.endpoint = endpoint != null ? endpoint.trim() : "";
    }

    @Override
    public String uploadAttendanceList(Long sessionId, MultipartFile file) {
        ensureClientConfigured();
        ValidatedFile validated = validateFile(file);

        String key = String.format("attendance-lists/sessions/%d/%s.%s",
                sessionId, UUID.randomUUID(), validated.extension());
        String contentDisposition = String.format(
                "attachment; filename=\"lista-presenca-sessao-%d.%s\"",
                sessionId, validated.extension());

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(validated.contentType())
                .contentDisposition(contentDisposition)
                .contentLength((long) validated.bytes().length)
                .build();

        s3Client.putObject(request, RequestBody.fromBytes(validated.bytes()));
        return key;
    }

    @Override
    public String generateDownloadUrl(String fileReference, String downloadFilename) {
        ensurePresignerConfigured();
        S3Location location = parseLocation(fileReference)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Invalid S3 attendance list reference"));

        String fullFilename = buildDownloadFilename(downloadFilename, location.key());

        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(location.bucket())
                .key(location.key())
                .responseContentDisposition("attachment; filename=\"" + fullFilename + "\"")
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(PRESIGNED_URL_DURATION)
                .getObjectRequest(getRequest)
                .build();

        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    @Override
    public void delete(String fileReference) {
        if (s3Client == null || fileReference == null || fileReference.isBlank()) {
            return;
        }
        Optional<S3Location> locationOpt = parseLocation(fileReference);
        if (locationOpt.isEmpty()) {
            return;
        }
        S3Location location = locationOpt.get();
        try {
            DeleteObjectRequest request = DeleteObjectRequest.builder()
                    .bucket(location.bucket())
                    .key(location.key())
                    .build();
            s3Client.deleteObject(request);
        } catch (Exception e) {
            log.warn("Failed to delete old S3 object s3://{}/{}: {}",
                    location.bucket(), location.key(), e.getMessage());
        }
    }

    public Optional<S3Location> parseLocation(String fileReference) {
        if (fileReference == null || fileReference.isBlank()) {
            return Optional.empty();
        }
        String trimmed = fileReference.trim();

        Matcher s3Matcher = S3_URI_PATTERN.matcher(trimmed);
        if (s3Matcher.matches()) {
            String key = s3Matcher.group(2);
            return key.contains("..")
                    ? Optional.empty()
                    : Optional.of(new S3Location(s3Matcher.group(1), key));
        }

        Matcher httpsMatcher = HTTPS_S3_PATTERN.matcher(trimmed);
        if (httpsMatcher.matches()) {
            String key = httpsMatcher.group(2);
            return key.contains("..")
                    ? Optional.empty()
                    : Optional.of(new S3Location(httpsMatcher.group(1), key));
        }

        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("s3://") || lower.startsWith("http://") || lower.startsWith("https://")) {
            return Optional.empty();
        }
        if (trimmed.contains("..") || bucket.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new S3Location(bucket, trimmed));
    }

    private ValidatedFile validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attendance list file must not be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File size exceeds 10MB limit");
        }

        String extension = extractExtension(file.getOriginalFilename())
                .filter(ALLOWED_EXTENSIONS::contains)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Invalid file extension. Allowed: .pdf, .jpg, .jpeg, .png"));

        String normalizedMime = normalizeMimeType(file.getContentType());
        String expectedMime = EXTENSION_TO_MIME.get(extension);
        if (!expectedMime.equals(normalizedMime)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid or mismatched MIME type. Allowed: application/pdf, image/jpeg, image/png");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Failed to read uploaded file", e);
        }

        if (bytes.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attendance list file must not be empty");
        }
        if (bytes.length > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File size exceeds 10MB limit");
        }

        byte[] expectedMagic = MIME_TO_MAGIC_BYTES.get(expectedMime);
        if (!startsWith(bytes, expectedMagic)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "File content does not match the declared file type");
        }

        return new ValidatedFile(bytes, expectedMime, extension);
    }

    private void ensureClientConfigured() {
        if (s3Client == null || bucket.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "S3 storage is not configured");
        }
    }

    private void ensurePresignerConfigured() {
        if (s3Presigner == null || bucket.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "S3 storage is not configured");
        }
    }

    private static String buildDownloadFilename(String downloadFilename, String key) {
        String baseName = (downloadFilename != null && !downloadFilename.isBlank())
                ? downloadFilename.trim()
                : extractFilename(key);
        return extractExtension(key)
                .filter(ext -> !baseName.toLowerCase(Locale.ROOT).endsWith("." + ext))
                .map(ext -> baseName + "." + ext)
                .orElse(baseName);
    }

    private static Optional<String> extractExtension(String filename) {
        if (filename == null || filename.isBlank()) {
            return Optional.empty();
        }
        int lastDot = filename.lastIndexOf('.');
        if (lastDot < 0 || lastDot == filename.length() - 1) {
            return Optional.empty();
        }
        return Optional.of(filename.substring(lastDot + 1).toLowerCase(Locale.ROOT));
    }

    private static String extractFilename(String key) {
        int lastSlash = key.lastIndexOf('/');
        return (lastSlash >= 0 && lastSlash < key.length() - 1) ? key.substring(lastSlash + 1) : key;
    }

    private static String normalizeMimeType(String contentType) {
        if (contentType == null) {
            return "";
        }
        int semicolon = contentType.indexOf(';');
        String base = (semicolon >= 0) ? contentType.substring(0, semicolon) : contentType;
        return base.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean startsWith(byte[] content, byte[] prefix) {
        if (content.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (content[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private record ValidatedFile(byte[] bytes, String contentType, String extension) {}

    public record S3Location(String bucket, String key) {}
}
