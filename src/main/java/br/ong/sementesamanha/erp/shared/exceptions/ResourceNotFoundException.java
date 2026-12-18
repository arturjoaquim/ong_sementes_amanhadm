package br.ong.sementesamanha.erp.shared.exceptions;

/**
 * Exceção para recursos não encontrados (HTTP 404 Not Found).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
