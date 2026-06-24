package com.kraken.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class LockedOrInvalidCaseException extends RuntimeException {
    public LockedOrInvalidCaseException(String message) {
        super(message);
    }
}