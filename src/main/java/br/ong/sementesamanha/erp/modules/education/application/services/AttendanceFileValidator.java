package br.ong.sementesamanha.erp.modules.education.application.services;

import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Shared validator for uploaded workshop attendance list files (size, extension, MIME type, and magic bytes).
 */
public final class AttendanceFileValidator {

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

    private AttendanceFileValidator() {
    }

    /**
     * Validates an uploaded attendance list file and returns its bytes, normalized MIME type, and extension.
     */
    public static ValidatedFile validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O arquivo da lista de presença não pode estar vazio.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O tamanho do arquivo excede o limite máximo de 10 MB.");
        }

        String extension = extractExtension(file.getOriginalFilename())
                .filter(ALLOWED_EXTENSIONS::contains)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Extensão de arquivo inválida. Formatos permitidos: .pdf, .jpg, .jpeg, .png."));

        String normalizedMime = normalizeMimeType(file.getContentType());
        String expectedMime = mimeTypeForExtension(extension)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Extensão de arquivo inválida. Formatos permitidos: .pdf, .jpg, .jpeg, .png."));

        if (!expectedMime.equals(normalizedMime)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tipo MIME inválido ou incompatível com a extensão. Permitidos: application/pdf, image/jpeg, image/png.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falha ao ler o arquivo enviado.", e);
        }

        if (bytes.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O arquivo da lista de presença não pode estar vazio.");
        }
        if (bytes.length > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O tamanho do arquivo excede o limite máximo de 10 MB.");
        }

        byte[] expectedMagic = MIME_TO_MAGIC_BYTES.get(expectedMime);
        if (!startsWith(bytes, expectedMagic)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "O conteúdo do arquivo não corresponde ao tipo de arquivo declarado.");
        }

        return new ValidatedFile(bytes, expectedMime, extension);
    }

    /**
     * Extracts the lowercase file extension (without leading dot) from a filename or path.
     */
    public static Optional<String> extractExtension(String filename) {
        if (filename == null || filename.isBlank()) {
            return Optional.empty();
        }
        int lastSlash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        int lastDot = filename.lastIndexOf('.');
        if (lastDot < 0 || lastDot <= lastSlash || lastDot == filename.length() - 1) {
            return Optional.empty();
        }
        return Optional.of(filename.substring(lastDot + 1).toLowerCase(Locale.ROOT));
    }

    /**
     * Maps a supported attendance file extension to its canonical MIME type.
     */
    public static Optional<String> mimeTypeForExtension(String extension) {
        if (extension == null || extension.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(EXTENSION_TO_MIME.get(extension.trim().toLowerCase(Locale.ROOT)));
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

    public record ValidatedFile(byte[] bytes, String contentType, String extension) {}
}
