package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record ExportBatchResponseDTO(
    @JsonProperty("execution_batch_id") String executionBatchId,
    @JsonProperty("cases_count") int casesCount,
    @JsonProperty("cases_success") int casesSuccess,
    @JsonProperty("cases_failed") int casesFailed,
    @JsonProperty("operation_status") String operationStatus,
    @JsonProperty("results") List<ExportCaseResultResponseDTO> results
) {
}
