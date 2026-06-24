package com.sqai.strategies.exception;

public class N8NServiceException extends RuntimeException {
    public N8NServiceException(String message) {
        super(message);
    }

    public N8NServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
