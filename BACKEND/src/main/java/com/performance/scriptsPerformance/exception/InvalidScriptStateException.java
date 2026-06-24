package com.performance.scriptsPerformance.exception;

/**
 * Excepción cuando el estado del script es inválido para la operación.
 */
public class InvalidScriptStateException extends RuntimeException {
    public InvalidScriptStateException(String currentState, String attemptedOperation) {
        super("No se puede " + attemptedOperation + " en script con estado: " + currentState);
    }

    public InvalidScriptStateException(String message) {
        super(message);
    }
}
