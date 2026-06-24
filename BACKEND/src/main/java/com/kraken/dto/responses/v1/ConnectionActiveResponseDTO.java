package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ConnectionActiveResponseDTO(
    String id,
    String provider,
    String project,
    @JsonProperty("project_key") String projectKey,
    String environment,
    String status,
    @JsonProperty("base_url") String baseUrl
) {
}
