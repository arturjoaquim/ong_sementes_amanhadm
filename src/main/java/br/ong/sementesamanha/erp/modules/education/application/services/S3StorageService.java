package br.ong.sementesamanha.erp.modules.education.application.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3", matchIfMissing = true)
public class S3StorageService implements FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

    public static final long MAX_FILE_SIZE_BYTES = AttendanceFileValidator.MAX_FILE_SIZE_BYTES;
    private static final Duration PRESIGNED_URL_DURATION = Duration.ofMinutes(5);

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
        AttendanceFileValidator.ValidatedFile validated = AttendanceFileValidator.validate(file);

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
                        HttpStatus.BAD_REQUEST, "Referência S3 da lista de presença inválida."));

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

    private void ensureClientConfigured() {
        if (s3Client == null || bucket.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "O armazenamento S3 não está configurado.");
        }
    }

    private void ensurePresignerConfigured() {
        if (s3Presigner == null || bucket.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "O armazenamento S3 não está configurado.");
        }
    }

    private static String buildDownloadFilename(String downloadFilename, String key) {
        String baseName = (downloadFilename != null && !downloadFilename.isBlank())
                ? downloadFilename.trim()
                : extractFilename(key);
        return AttendanceFileValidator.extractExtension(key)
                .filter(ext -> !baseName.toLowerCase(Locale.ROOT).endsWith("." + ext))
                .map(ext -> baseName + "." + ext)
                .orElse(baseName);
    }

    private static String extractFilename(String key) {
        int lastSlash = key.lastIndexOf('/');
        return (lastSlash >= 0 && lastSlash < key.length() - 1) ? key.substring(lastSlash + 1) : key;
    }

    public record S3Location(String bucket, String key) {}
}
