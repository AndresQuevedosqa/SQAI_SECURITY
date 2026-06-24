package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ValidationResult(
    boolean valid,
    String message,
    @JsonProperty("organization_id") String organizationId,
    @JsonProperty("connection_id") String connectionId,
    @JsonProperty("cases_count") int casesCount
) {
    public static ValidationResult ok(String organizationId, String connectionId, int casesCount) {
        return new ValidationResult(true, "OK", organizationId, connectionId, casesCount);
    }
}
