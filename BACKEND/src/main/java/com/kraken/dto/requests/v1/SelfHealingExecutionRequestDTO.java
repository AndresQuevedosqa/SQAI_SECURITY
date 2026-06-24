package com.kraken.dto.requests.v1;

import com.kraken.models.SelfHealingExecution.SelfHealingStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * DTO de solicitud para registrar o actualizar una ejecución de self-healing.
 * Permite recibir el estado, reporte de logs, y los locators antiguos/nuevos
 * involucrados en la curación automática.
 */
@Data
public class SelfHealingExecutionRequestDTO {

    @NotNull
    private SelfHealingStatus status;

    @NotBlank
    private String executionId;

    private String report;

    /**
     * Lista de locators originales que fallaron y activaron el self-healing.
     * Se almacena como JSON para permitir múltiples valores por ejecución.
     */
    private List<String> locatorsOld;

    /**
     * Lista de locators corregidos aplicados exitosamente por el self-healing.
     * Corresponde en posición con locatorsOld.
     */
    private List<String> locatorsNew;
}
