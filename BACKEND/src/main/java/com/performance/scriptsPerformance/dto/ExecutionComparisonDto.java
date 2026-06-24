package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExecutionComparisonDto {
    
    private PerformanceExecutionDto current;
    private PerformanceExecutionDto reference;
    private Long avgResponseTimeDelta;   // current - reference (ms)
    private Long totalRequestsDelta;
    private Long totalErrorsDelta;
    private Double errorRateDelta;       // porcentaje
    private String comparisonSummary;
}
