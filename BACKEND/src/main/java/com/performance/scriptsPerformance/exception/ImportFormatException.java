package com.performance.scriptsPerformance.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.BAD_REQUEST)
public class ImportFormatException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private final String format;
    
    public ImportFormatException(String format, String message) {
        super("Error al importar formato " + format + ": " + message);
        this.format = format;
    }
    
    public ImportFormatException(String format, String message, Throwable cause) {
        super("Error al importar formato " + format + ": " + message, cause);
        this.format = format;
    }
    
    public String getFormat() {
        return format;
    }
}
