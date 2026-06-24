package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SelfHealingMetricsResponseDTO(
        @JsonProperty("total_healing_events") long totalHealingEvents,
        @JsonProperty("successful_healing_events") long successfulHealingEvents,
        @JsonProperty("healing_success_rate") double healingSuccessRate,
        @JsonProperty("corrected_scripts") long correctedScripts,
        @JsonProperty("estimated_saved_minutes") long estimatedSavedMinutes,
        @JsonProperty("estimated_saved_hours") double estimatedSavedHours
) {
}