package com.performance.scriptsPerformance.exception;

/**
 * Excepción cuando una colección no es encontrada.
 */
public class CollectionNotFoundException extends RuntimeException {
    public CollectionNotFoundException(String collectionId) {
        super("Colección no encontrada: " + collectionId);
    }

    public CollectionNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
