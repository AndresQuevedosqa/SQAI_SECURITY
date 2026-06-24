package com.kraken.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Excepción lanzada cuando se recibe un argumento ilegal o inapropiado
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class CustomIllegalArgumentException extends RuntimeException {

    public CustomIllegalArgumentException(String message) {
        super(message);
    }

    public CustomIllegalArgumentException(String message, Throwable cause) {
        super(message, cause);
    }

    public CustomIllegalArgumentException(String resourceName, String fieldName, Object fieldValue) {
        super(String.format("Invalid argument for %s.%s: '%s'", resourceName, fieldName, fieldValue));
    }
}