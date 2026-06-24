package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public record ExportHistoryItemResponseDTO(
    String id,
    String testCaseId,
    String connectionId,
    String provider,
    String project,
    String environment,
    String sprintOrFolder,
    String externalId,
    String externalUrl,
    String exportStatus,
    String errorDetail,
    LocalDateTime exportDate,
    String executionBatchId
) {}
