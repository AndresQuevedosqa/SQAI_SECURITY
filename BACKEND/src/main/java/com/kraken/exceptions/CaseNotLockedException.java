package com.kraken.exceptions;

/**
 * Excepcion lanzada cuando se intenta desbloquear un caso que no esta bloqueado.
 */
public class CaseNotLockedException extends IllegalOperationException {

    public CaseNotLockedException(String message) {
        super(message);
    }
}
