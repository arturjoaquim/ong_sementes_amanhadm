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
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class S3StorageService {

    private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;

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
    private final String bucket;
    private final String region;
    private final String endpoint;

    @Autowired
    public S3StorageService(
            ObjectProvider<S3Client> s3ClientProvider,
            @Value("${app.s3.attendance-bucket:}") String bucket,
            @Value("${app.s3.region:us-east-1}") String region,
            @Value("${app.s3.endpoint:}") String endpoint) {
        this(s3ClientProvider.getIfAvailable(), bucket, region, endpoint);
    }

    public S3StorageService(S3Client s3Client, String bucket, String region, String endpoint) {
        this.s3Client = s3Client;
        this.bucket = bucket != null ? bucket.trim() : "";
        this.region = (region != null && !region.isBlank()) ? region.trim() : "us-east-1";
        this.endpoint = endpoint != null ? endpoint.trim() : "";
    }

    public String uploadAttendanceList(Long sessionId, MultipartFile file) {
        ensureConfigured();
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

        if (!endpoint.isBlank()) {
            return String.format("s3://%s/%s", bucket, key);
        }
        return String.format("https://%s.s3.%s.amazonaws.com/%s", bucket, region, key);
    }

    public DownloadedFile download(String s3Link) {
        ensureConfigured();
        S3Location location = parseS3Link(s3Link)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Invalid S3 attendance list link"));

        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(location.bucket())
                .key(location.key())
                .build();

        try {
            ResponseBytes<GetObjectResponse> responseBytes = s3Client.getObjectAsBytes(request);
            byte[] content = responseBytes.asByteArray();
            String filename = extractFilename(location.key());
            String extension = extractExtension(filename).orElse("bin");
            String contentType = responseBytes.response().contentType();
            if (contentType == null || contentType.isBlank()) {
                contentType = EXTENSION_TO_MIME.getOrDefault(extension, "application/octet-stream");
            }
            return new DownloadedFile(content, contentType, extension, filename);
        } catch (NoSuchKeyException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Attendance list file not found in storage");
        }
    }

    public void delete(String s3Link) {
        if (s3Client == null || s3Link == null || s3Link.isBlank()) {
            return;
        }
        Optional<S3Location> locationOpt = parseS3Link(s3Link);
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

    public Optional<S3Location> parseS3Link(String s3Link) {
        if (s3Link == null || s3Link.isBlank()) {
            return Optional.empty();
        }
        String trimmed = s3Link.trim();
        Matcher s3Matcher = S3_URI_PATTERN.matcher(trimmed);
        if (s3Matcher.matches()) {
            return Optional.of(new S3Location(s3Matcher.group(1), s3Matcher.group(2)));
        }
        Matcher httpsMatcher = HTTPS_S3_PATTERN.matcher(trimmed);
        if (httpsMatcher.matches()) {
            return Optional.of(new S3Location(httpsMatcher.group(1), httpsMatcher.group(2)));
        }
        return Optional.empty();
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

    private void ensureConfigured() {
        if (s3Client == null || bucket.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "S3 storage is not configured");
        }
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

    public record DownloadedFile(byte[] content, String contentType, String extension, String filename) {}
}
