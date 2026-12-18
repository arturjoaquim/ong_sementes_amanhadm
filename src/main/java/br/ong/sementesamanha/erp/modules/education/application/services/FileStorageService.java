package br.ong.sementesamanha.erp.modules.education.application.services;

import org.springframework.web.multipart.MultipartFile;

/**
 * Abstração para armazenamento de arquivos (S3, sistema de arquivos local, outro provedor, etc.),
 * desacoplando os serviços de aplicação da implementação concreta de storage.
 */
public interface FileStorageService {

    String uploadAttendanceList(Long sessionId, MultipartFile file);

    String generateDownloadUrl(String fileReference, String downloadFilename);

    void delete(String fileReference);
}
