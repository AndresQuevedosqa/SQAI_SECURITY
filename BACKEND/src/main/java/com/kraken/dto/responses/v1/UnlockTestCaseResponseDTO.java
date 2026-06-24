package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public record UnlockTestCaseResponseDTO(
    @JsonProperty("is_locked") boolean locked,
    @JsonProperty("is_ready") boolean isReady,
    @JsonProperty("unlocked_by") String unlockedBy,
    @JsonProperty("unlock_date") LocalDateTime unlockDate,
    @JsonProperty("unlock_reason") String unlockReason,
    @JsonProperty("id") String id
) {}
