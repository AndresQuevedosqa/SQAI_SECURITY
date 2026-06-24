package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.domain.Page;

public record ExportStatusResponseDTO(
    @JsonProperty("is_locked") boolean locked,
    @JsonProperty("is_ready") boolean isReady,
    @JsonProperty("history") Page<ExportHistoryItemResponseDTO> history
) {
}
