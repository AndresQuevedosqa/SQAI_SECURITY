package com.kraken.exceptions;

import org.springframework.http.HttpStatus;

/**
 * Excepción para cuando se excede el límite de casos permitidos en una exportación.
 */
public class TooManyCasesException extends RuntimeException {
    public TooManyCasesException(String message) {
        super(message);
    }
}
