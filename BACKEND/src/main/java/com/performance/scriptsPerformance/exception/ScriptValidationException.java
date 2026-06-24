package com.performance.scriptsPerformance.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Excepción cuando la validación de script falla.
 */
@ResponseStatus(value = HttpStatus.BAD_REQUEST)
public class ScriptValidationException extends RuntimeException {
    public ScriptValidationException(String validationMessage) {
        super("Validación fallida: " + validationMessage);
    }

    public ScriptValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
