package com.performance.scriptsPerformance.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.NOT_FOUND)
public class ExecutionNotFoundException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private final String executionId;
    
    public ExecutionNotFoundException(String executionId) {
        super("Ejecución no encontrada: " + executionId);
        this.executionId = executionId;
    }
    
    public String getExecutionId() {
        return executionId;
    }
}
