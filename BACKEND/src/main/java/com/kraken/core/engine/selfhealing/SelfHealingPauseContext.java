package com.kraken.core.engine.selfhealing;

import com.kraken.dto.responses.v1.SelfHealingResultDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfHealingPauseContext {
    private String executionId;
    private String testAutomationId;
    private String reason;
    private SelfHealingResultDTO pendingSelection;
    private LocalDateTime pausedAt;
    private boolean resolved;
}
