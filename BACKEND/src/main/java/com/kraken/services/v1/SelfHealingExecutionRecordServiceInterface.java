package com.kraken.services.v1;

import com.kraken.dto.requests.v1.SelfHealingExecutionRecordRequestDTO;
import com.kraken.dto.responses.v1.SelfHealingExecutionRecordResponseDTO;
import com.kraken.models.SelfHealingExecution.SelfHealingStatus;

import java.util.List;


/**
 * Interfaz de servicio para la gestión de registros de ejecuciones de self-healing.
 */
public interface SelfHealingExecutionRecordServiceInterface {

    SelfHealingExecutionRecordResponseDTO createRecord(SelfHealingExecutionRecordRequestDTO request);

    SelfHealingExecutionRecordResponseDTO createAutomaticRecord(String executionId,
                                                                String userId,
                                                                SelfHealingStatus status,
                                                                String report,
                                                                List<String> locatorsOld,
                                                                List<String> locatorsNew);

    List<SelfHealingExecutionRecordResponseDTO> getByExecutionId(String executionId);

    SelfHealingExecutionRecordResponseDTO getById(String id);
}
