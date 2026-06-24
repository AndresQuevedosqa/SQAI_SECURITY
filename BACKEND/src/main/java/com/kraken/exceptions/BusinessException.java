/**
 * Excepción que se lanza cuando ocurre un conflicto en la lógica de negocio.
 */
package com.kraken.exceptions;
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
    public BusinessException(String message, Throwable cause) {
        super(message, cause);
    }
}