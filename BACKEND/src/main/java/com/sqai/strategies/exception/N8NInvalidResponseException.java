package com.sqai.strategies.exception;

public class N8NInvalidResponseException extends RuntimeException {
    public N8NInvalidResponseException(String message) {
        super(message);
    }

    public N8NInvalidResponseException(String message, Throwable cause) {
        super(message, cause);
    }
}
