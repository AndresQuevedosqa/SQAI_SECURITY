package com.kraken.dto.responses.v1;

import com.kraken.models.TestAutomationExecution.ExecutionStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
/**
 * DTO de respuesta que representa la información detallada de una ejecución de automatización de pruebas.
 * Consulta para devolver información detallada sobre ejecuciones de automatización de pruebas, incluyendo su estado, autoría,
 * y los registros de self-healing asociados.
 */

@Data
@Builder
public class TestAutomationExecutionResponseDTO {
    private String id;
    private ExecutionStatus status;
    private Boolean selfHealingAvailable;
    private Boolean selfHealingApplied;
    private String comment;
    private LocalDateTime createdAt;
    private String createdBy;
    private String testAutomationName;
    private String testAutomationTitle;
    private String environmentTest;
    private String logs;
    private List<SelfHealingEventDetailResponseDTO> selfHealingEvents;

    /**
     * Registros de ejecuciones de self-healing asociados a esta ejecución.
     * Cada registro contiene los locators originales y los locators corregidos
     * en formato de lista para que el front los pinte individualmente.
     */
    private List<SelfHealingExecutionRecordResponseDTO> selfHealingExecutionRecords;
}
