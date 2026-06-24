package com.kraken.core.engine.selfhealing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StagedHealedLocator {
    private String executionId;
    private String testAutomationName;
    private String originalLocator;
    private String healedLocatorType;
    private String healedLocatorValue;
    private Integer scoreConfianza;
    private String source;
    private String strategy;
    private LocalDateTime stagedAt;
}
