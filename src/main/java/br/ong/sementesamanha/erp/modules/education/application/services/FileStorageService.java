package br.ong.sementesamanha.erp.modules.education.application.services;

import org.springframework.web.multipart.MultipartFile;

import java.util.Optional;

/**
 * Abstração para armazenamento de arquivos (S3, sistema de arquivos local, outro provedor, etc.),
 * desacoplando os serviços de aplicação da implementação concreta de storage.
 */
public interface FileStorageService {

    String uploadAttendanceList(Long sessionId, MultipartFile file);

    String generateDownloadUrl(String fileReference, String downloadFilename);

    default Optional<StoredFile> readFile(String fileReference) {
        return Optional.empty();
    }

    void delete(String fileReference);

    record StoredFile(byte[] content, String contentType, String extension, String filename) {}
}
