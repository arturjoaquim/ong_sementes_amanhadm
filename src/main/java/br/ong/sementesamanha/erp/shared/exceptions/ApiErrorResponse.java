package br.ong.sementesamanha.erp.shared.exceptions;

import java.time.Instant;
import java.util.Map;

/**
 * Contrato padronizado de resposta de erro da API para consumo pelo front-end por status HTTP.
 */
public record ApiErrorResponse(
        int status,
        String error,
        String message,
        Map<String, String> fieldErrors,
        Instant timestamp,
        String path
) {
}
