package com.sqai.krakenassistant.service;

import org.springframework.http.HttpStatus;

/**
 * Excepción de dominio de FEAT-14. Lleva el código de error canónico (§5 del spec)
 * y el HTTP status correspondiente para que el ExceptionHandler lo mapee.
 */
public class KrakenAiException extends RuntimeException {

    private final String errorCode;
    private final HttpStatus httpStatus;

    public KrakenAiException(String errorCode, HttpStatus httpStatus, String message) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public String getErrorCode() { return errorCode; }
    public HttpStatus getHttpStatus() { return httpStatus; }
}