package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ConnectionDestinationResponseDTO(
    String id,
    String name,
    String path,
    String type,
    String state,
    @JsonProperty("display_name") String displayName,
    boolean selectable
) {
}
