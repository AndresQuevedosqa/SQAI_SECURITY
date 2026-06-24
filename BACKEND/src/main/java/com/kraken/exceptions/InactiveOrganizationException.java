package com.kraken.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Excepción lanzada cuando un usuario intenta acceder a recursos
 * pero su organización asociada está inactiva
 */
@ResponseStatus(value = HttpStatus.FORBIDDEN)
public class InactiveOrganizationException extends RuntimeException {
    
    public InactiveOrganizationException() {
        super("No tienes permisos para acceder a este módulo");
    }

    public InactiveOrganizationException(String message) {
        super(message);
    }

    public InactiveOrganizationException(String message, Throwable cause) {
        super(message, cause);
    }
}
