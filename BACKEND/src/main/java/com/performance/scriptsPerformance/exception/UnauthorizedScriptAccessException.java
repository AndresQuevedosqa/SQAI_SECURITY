package com.performance.scriptsPerformance.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Excepción cuando un usuario no tiene autorización para acceder a un script.
 */
@ResponseStatus(value = HttpStatus.FORBIDDEN)
public class UnauthorizedScriptAccessException extends RuntimeException {
    public UnauthorizedScriptAccessException(String userId, String scriptId) {
        super("Usuario " + userId + " no autorizado para acceder a script " + scriptId);
    }

    public UnauthorizedScriptAccessException(String message) {
        super(message);
    }
}
