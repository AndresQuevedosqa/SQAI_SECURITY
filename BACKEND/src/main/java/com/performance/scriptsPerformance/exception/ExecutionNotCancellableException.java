package com.performance.scriptsPerformance.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.CONFLICT)
public class ExecutionNotCancellableException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private final String executionId;
    
    public ExecutionNotCancellableException(String executionId, String currentStatus) {
        super("La ejecución " + executionId + " no puede ser cancelada en estado: " + currentStatus);
        this.executionId = executionId;
    }
    
    public String getExecutionId() {
        return executionId;
    }
}
