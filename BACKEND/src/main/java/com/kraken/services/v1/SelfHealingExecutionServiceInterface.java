package com.kraken.services.v1;

import com.kraken.dto.requests.v1.SelfHealingExecutionRequestDTO;
import com.kraken.dto.responses.v1.SelfHealingExecutionResponseDTO;

import java.util.List;

/**
 * Interfaz de servicio para la gestión de ejecuciones de self-healing.
 */
public interface SelfHealingExecutionServiceInterface {

    SelfHealingExecutionResponseDTO createExecution(SelfHealingExecutionRequestDTO request);

    List<SelfHealingExecutionResponseDTO> getByExecutionId(String executionId);

    SelfHealingExecutionResponseDTO getById(String id);
}
