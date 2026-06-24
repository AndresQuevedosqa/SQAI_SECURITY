package com.kraken.dto.requests.v1;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UnlockTestCaseRequestDTO {

    @NotBlank(message = "unlock_reason is required")
    @Size(min = 10, max = 1000, message = "unlock_reason must be between 10 and 1000 chars")
    @JsonProperty("unlock_reason")
    private String unlockReason;
}
