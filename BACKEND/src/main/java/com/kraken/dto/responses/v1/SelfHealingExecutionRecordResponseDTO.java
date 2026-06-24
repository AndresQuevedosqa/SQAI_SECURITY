package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.kraken.models.SelfHealingExecution.SelfHealingStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO de respuesta con la información de un registro de ejecución de self-healing.
 * Contiene los locators originales y los locators curados en formato de lista,
 * para que el front pueda pintarlos por separado.
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SelfHealingExecutionRecordResponseDTO {

    private String id;

    /** ID del usuario que ejecutó el test en el cual ocurrió el self-healing. */
    private String userId;

    /** Nombre de usuario (username) para mostrar en el front. */
    private String userUsername;

    private SelfHealingStatus status;

    private LocalDateTime executedAt;

    /** Logs / reporte de la ejecución de self-healing (puede ser JSON o texto). */
    private String report;

    /**
     * Locators originales que fallaron y que activaron el self-healing.
     * El front debe pintarlos individualmente.
     */
    private List<String> locatorsOld;

    /**
     * Locators corregidos aplicados exitosamente por el self-healing.
     * Corresponde en índice con locatorsOld.
     */
    private List<String> locatorsNew;

    /** ID de la ejecución de automatización padre. */
    private String executionId;
}
