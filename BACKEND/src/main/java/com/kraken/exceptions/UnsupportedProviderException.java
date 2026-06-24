package com.kraken.exceptions;

public class UnsupportedProviderException extends IllegalOperationException {

    public UnsupportedProviderException(String message) {
        super(message);
    }
}