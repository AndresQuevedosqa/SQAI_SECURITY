package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefinementExportResponseDTO {

    private int requested;

    private int exported;

    @JsonProperty("exported_ids")
    @Builder.Default
    private List<Long> exportedIds = new ArrayList<>();

    @JsonProperty("already_exported_ids")
    @Builder.Default
    private List<Long> alreadyExportedIds = new ArrayList<>();
}
