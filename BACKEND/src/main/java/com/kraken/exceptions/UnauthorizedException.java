/**
 * Excepción que se lanza cuando la operación solicitada no está permitida
 * debido a restricciones de seguridad o permisos insuficientes.
 */
package com.kraken.exceptions;

public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}