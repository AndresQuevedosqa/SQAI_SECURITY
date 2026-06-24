package com.kraken.exceptions;

/**
 * Excepcion lanzada cuando el destino de exportacion (sprint/carpeta) no existe.
 */
public class DestinationNotFoundException extends IllegalOperationException {

    public DestinationNotFoundException(String message) {
        super(message);
    }
}
