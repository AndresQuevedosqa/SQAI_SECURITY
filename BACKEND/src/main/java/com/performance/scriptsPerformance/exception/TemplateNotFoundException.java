package com.performance.scriptsPerformance.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.NOT_FOUND)
public class TemplateNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String templateId;

    public TemplateNotFoundException(String templateId) {
        super("Plantilla no encontrada: " + templateId);
        this.templateId = templateId;
    }

    public String getTemplateId() {
        return templateId;
    }
}
