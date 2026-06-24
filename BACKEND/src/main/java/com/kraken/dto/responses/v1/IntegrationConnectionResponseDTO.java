package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public record IntegrationConnectionResponseDTO(
    String id,
    String provider,
    String project,
    @JsonProperty("project_key") String projectKey,
    String environment,
    String status,
    @JsonProperty("base_url") String baseUrl,
    String email,
    @JsonProperty("created_at") LocalDateTime createdAt,
    @JsonProperty("updated_at") LocalDateTime updatedAt
) {
}
