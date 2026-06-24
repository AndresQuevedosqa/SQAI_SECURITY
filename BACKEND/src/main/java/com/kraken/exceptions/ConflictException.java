/**
 * Excepción que se lanza cuando ocurre un conflicto en la lógica de negocio.
 */
package com.kraken.exceptions;

public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}