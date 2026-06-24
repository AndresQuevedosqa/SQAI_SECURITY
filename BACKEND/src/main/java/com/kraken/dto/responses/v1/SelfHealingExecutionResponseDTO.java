package com.kraken.dto.responses.v1;

import com.kraken.models.TestAutomationExecution.ExecutionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfHealingExecutionResponseDTO {
    private String executionId;
    private String testName;
    private ExecutionStatus status;
    private Boolean selfHealingEnabled;
    private Boolean selfHealingAvailable;
    private Boolean selfHealingTriggered;
    private Boolean selfHealingApplied;
    private String message;
}