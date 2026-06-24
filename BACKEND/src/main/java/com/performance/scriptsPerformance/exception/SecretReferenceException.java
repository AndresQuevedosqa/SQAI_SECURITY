package com.performance.scriptsPerformance.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.CONFLICT)
public class SecretReferenceException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private final String secretId;
    
    public SecretReferenceException(String secretId, String message) {
        super("No se puede borrar secreto " + secretId + ": " + message);
        this.secretId = secretId;
    }
    
    public String getSecretId() {
        return secretId;
    }
}
