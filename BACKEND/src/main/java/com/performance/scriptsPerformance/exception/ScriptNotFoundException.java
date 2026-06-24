package com.performance.scriptsPerformance.exception;

/**
 * Excepción cuando un script no es encontrado.
 */
public class ScriptNotFoundException extends RuntimeException {
    public ScriptNotFoundException(String scriptId) {
        super("Script no encontrado: " + scriptId);
    }

    public ScriptNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
