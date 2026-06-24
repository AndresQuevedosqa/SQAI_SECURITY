package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InitiateExecutionDto {
    
    private String scriptId;
    private String executionMode; // SMOKE, LOAD, STRESS
    private String environmentId;
    private String label;
    private String stepId;
}
