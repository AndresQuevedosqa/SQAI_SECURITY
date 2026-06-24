package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public record SelfHealingAuditItemResponseDTO(
        String id,
        @JsonProperty("execution_id") String executionId,
        @JsonProperty("script_id") String scriptId,
        @JsonProperty("script_name") String scriptName,
        @JsonProperty("locator_old") String locatorOld,
        @JsonProperty("locator_new") String locatorNew,
        Integer score,
        String strategy,
        String source,
        @JsonProperty("event_status") String eventStatus,
        @JsonProperty("organization_id") String organizationId,
        @JsonProperty("application_id") String applicationId,
        @JsonProperty("user_id") String userId,
        @JsonProperty("created_at") LocalDateTime createdAt
) {
}