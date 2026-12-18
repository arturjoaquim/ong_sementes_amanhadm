package br.ong.sementesamanha.erp.modules.education.application.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Local filesystem implementation of {@link FileStorageService} for development environments.
 */
@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalFileStorageService implements FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalFileStorageService.class);

    private static final Pattern SESSION_KEY_PATTERN =
            Pattern.compile("^attendance-lists/sessions/(\\d+)/.+$");
    private static final Pattern TRAILING_ID_PATTERN =
            Pattern.compile("(\\d+)(?:\\.[^.]+)?$");

    private final Path baseDir;

    public LocalFileStorageService(@Value("${app.storage.local.base-dir:./uploads}") String baseDir) {
        String effectiveDir = (baseDir == null || baseDir.isBlank()) ? "./uploads" : baseDir.trim();
        this.baseDir = Path.of(effectiveDir).toAbsolutePath().normalize();
    }

    @Override
    public String uploadAttendanceList(Long sessionId, MultipartFile file) {
        if (sessionId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O identificador da sessão não pode ser nulo.");
        }
        AttendanceFileValidator.ValidatedFile validated = AttendanceFileValidator.validate(file);

        String key = String.format("attendance-lists/sessions/%d/%s.%s",
                sessionId, UUID.randomUUID(), validated.extension());
        Path target = resolveSafePath(key)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Caminho de armazenamento local inválido."));

        try {
            Files.createDirectories(target.getParent());
            Files.write(target, validated.bytes());
            return key;
        } catch (IOException e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível salvar o arquivo da lista de presença localmente.", e);
        }
    }

    @Override
    public String generateDownloadUrl(String fileReference, String downloadFilename) {
        resolveExistingFile(fileReference);
        String sessionId = extractSessionId(fileReference, downloadFilename);
        return "/workshops/sessions/" + sessionId + "/attendance-list/file";
    }

    @Override
    public Optional<StoredFile> readFile(String fileReference) {
        Path filePath = resolveExistingFile(fileReference);
        byte[] content;
        try {
            content = Files.readAllBytes(filePath);
        } catch (IOException e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível ler o arquivo da lista de presença no armazenamento local.", e);
        }

        String filename = filePath.getFileName().toString();
        String extension = AttendanceFileValidator.extractExtension(filename).orElse("");
        String contentType = AttendanceFileValidator.mimeTypeForExtension(extension)
                .orElse("application/octet-stream");

        return Optional.of(new StoredFile(content, contentType, extension, filename));
    }

    @Override
    public void delete(String fileReference) {
        Optional<Path> targetOpt = resolveSafePath(fileReference);
        if (targetOpt.isEmpty()) {
            return;
        }
        try {
            Files.deleteIfExists(targetOpt.get());
        } catch (IOException e) {
            log.warn("Failed to delete local attendance list file {}: {}", fileReference, e.getMessage());
        }
    }

    private Path resolveExistingFile(String fileReference) {
        Path path = resolveSafePath(fileReference)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Referência do arquivo da lista de presença inválida."));
        if (!Files.isRegularFile(path)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Arquivo da lista de presença não encontrado.");
        }
        return path;
    }

    private Optional<Path> resolveSafePath(String fileReference) {
        if (fileReference == null || fileReference.isBlank()) {
            return Optional.empty();
        }
        String trimmed = fileReference.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("s3://") || lower.startsWith("http://") || lower.startsWith("https://")) {
            return Optional.empty();
        }
        if (trimmed.contains("\\") || trimmed.indexOf('\0') >= 0 || trimmed.startsWith("/")) {
            return Optional.empty();
        }
        try {
            Path resolved = baseDir.resolve(trimmed).normalize();
            if (!resolved.startsWith(baseDir) || resolved.equals(baseDir)) {
                return Optional.empty();
            }
            return Optional.of(resolved);
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    private static String extractSessionId(String fileReference, String downloadFilename) {
        Matcher keyMatcher = SESSION_KEY_PATTERN.matcher(fileReference.trim());
        if (keyMatcher.matches()) {
            return keyMatcher.group(1);
        }
        if (downloadFilename != null && !downloadFilename.isBlank()) {
            Matcher nameMatcher = TRAILING_ID_PATTERN.matcher(downloadFilename.trim());
            if (nameMatcher.find()) {
                return nameMatcher.group(1);
            }
        }
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Não foi possível identificar a sessão para o download local.");
    }
}
