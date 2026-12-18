package br.ong.sementesamanha.erp.shared.exceptions;

/**
 * Exceção para conflitos de unicidade ou estado (HTTP 409 Conflict).
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
