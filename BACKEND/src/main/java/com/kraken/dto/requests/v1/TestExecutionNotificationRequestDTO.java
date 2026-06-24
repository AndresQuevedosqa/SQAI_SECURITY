/**
 * DTO de solicitud para enviar notificaciones relacionadas con la ejecución de pruebas automatizada
 * Este DTO se utiliza en operaciones de notificación de ejecuciones de pruebas automatizadas, asegurando que los datos enviados incluyan la referencia a la ejecución,
 * la automatización asociada y el estado actual, además de permitir adjuntar un mensaje descriptivo.
 */
package com.kraken.dto.requests.v1;

import com.kraken.models.Notification.ExecutionStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class TestExecutionNotificationRequestDTO {
    @NotNull
    private String executionId;
    
    @NotNull
    private String testAutomationId;
    
    @NotNull
    private ExecutionStatus executionStatus;
    
    private String message;
}
