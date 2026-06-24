package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public record ExportAuditItemResponseDTO(
    String id,
    @JsonProperty("timestamp") LocalDateTime timestamp,
    @JsonProperty("user_id") String userId,
    String username,
    @JsonProperty("organization_id") String organizationId,
    @JsonProperty("connection_id") String connectionId,
    String provider,
    String project,
    String environment,
    @JsonProperty("sprint_or_folder") String sprintOrFolder,
    @JsonProperty("cases_count") Integer casesCount,
    @JsonProperty("cases_success") Integer casesSuccess,
    @JsonProperty("cases_failed") Integer casesFailed,
    @JsonProperty("operation_status") String operationStatus,
    @JsonProperty("execution_batch_id") String executionBatchId,
    @JsonProperty("error_code") String errorCode
) {
}
