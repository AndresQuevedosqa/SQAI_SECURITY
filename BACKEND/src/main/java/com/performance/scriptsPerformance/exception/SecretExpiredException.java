package com.performance.scriptsPerformance.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.GONE)
public class SecretExpiredException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private final String secretId;
    
    public SecretExpiredException(String secretId) {
        super("Secreto expirado: " + secretId);
        this.secretId = secretId;
    }
    
    public String getSecretId() {
        return secretId;
    }
}
