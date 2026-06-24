package com.kraken.dto.requests.v1;

import com.kraken.models.TestAutomationExecution.ExecutionStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

/**
 * DTO de solicitud para gestionar la ejecución de una automatización de pruebas.
 * Se utiliza en operaciones de creación o actualización de ejecuciones de pruebas automatizadas,
 * asegurando que los datos enviados incluyan el estado y la referencia a la automatización, además de permitir adjuntar información contextual como comentarios, logs y reportes.
 */
@Data
public class TestAutomationExecutionRequestDTO {
    @NotNull
    private ExecutionStatus status;
    
    private String comment;
    
    @NotNull
    private String testAutomationId;
    
    private String environmentTest;
    
    private Map<String, Object> logs;
    
    private Map<String, Object> report;
}
