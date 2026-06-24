package com.kraken.dto.requests.v1;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RetryExportRequestDTO {

    @NotBlank(message = "Execution batch ID is required")
    @JsonProperty("execution_batch_id")
    private String executionBatchId;

    @NotNull(message = "Test automation ID is required")
    @JsonProperty("test_automation_id")
    private String testAutomationId;
}
