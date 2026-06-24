package com.sqai.strategies.exception;

import org.springframework.http.HttpStatus;

/**
 * Domain exception for FEAT-10 business rule violations.
 * Carries a spec-defined error code and the intended HTTP status.
 */
public class RiskDomainException extends RuntimeException {

    private final String code;
    private final HttpStatus httpStatus;

    public RiskDomainException(String code, HttpStatus httpStatus, String message) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public String getCode() { return code; }
    public HttpStatus getHttpStatus() { return httpStatus; }
}
