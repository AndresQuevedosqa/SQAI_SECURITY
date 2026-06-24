package com.kraken.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Excepción lanzada cuando una operación no puede realizarse debido al estado actual del sistema
 */
@ResponseStatus(HttpStatus.CONFLICT)
public class CustomIllegalStateException extends RuntimeException {

    public CustomIllegalStateException(String message) {
        super(message);
    }

    public CustomIllegalStateException(String message, Throwable cause) {
        super(message, cause);
    }

    public CustomIllegalStateException(String resourceName, String currentState, String requiredState) {
        super(String.format("Resource %s is in state '%s' but required state is '%s'", 
              resourceName, currentState, requiredState));
    }
}