package br.ong.sementesamanha.erp.shared.exceptions;

/**
 * Exceção para violações de regras de negócio (HTTP 422 Unprocessable Entity).
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
    }
}
