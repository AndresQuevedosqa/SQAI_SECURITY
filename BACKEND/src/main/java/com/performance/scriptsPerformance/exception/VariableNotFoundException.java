package com.performance.scriptsPerformance.exception;

/**
 * Excepción cuando una variable de ambiente no es encontrada.
 */
public class VariableNotFoundException extends RuntimeException {
    public VariableNotFoundException(String variableId) {
        super("Variable no encontrada: " + variableId);
    }

    public VariableNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
