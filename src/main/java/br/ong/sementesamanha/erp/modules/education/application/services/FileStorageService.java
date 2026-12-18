package br.ong.sementesamanha.erp.modules.education.application.services;

import org.springframework.web.multipart.MultipartFile;

/**
 * Abstração para armazenamento de arquivos (S3, sistema de arquivos local, outro provedor, etc.),
 * desacoplando os serviços de aplicação da implementação concreta de storage.
 */
public interface FileStorageService {

    String uploadAttendanceList(Long sessionId, MultipartFile file);

    StoredFile download(String fileReference);

    void delete(String fileReference);

    record StoredFile(byte[] content, String contentType, String extension, String filename) {}
}
