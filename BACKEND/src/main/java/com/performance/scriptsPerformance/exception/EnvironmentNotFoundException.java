package com.performance.scriptsPerformance.exception;

/**
 * Excepción cuando un ambiente no es encontrado.
 */
public class EnvironmentNotFoundException extends RuntimeException {
    public EnvironmentNotFoundException(String environmentId) {
        super("Ambiente no encontrado: " + environmentId);
    }

    public EnvironmentNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
