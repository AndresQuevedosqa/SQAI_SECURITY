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
public class ResultsComparisonDto {

    private MetricsDto currentMetrics;
    private MetricsDto referenceMetrics;

    private Long avgResponseTimeDeltaMs;
    private Long p95DeltaMs;
    private Long p99DeltaMs;
    private Double errorRateDelta;
    private Double throughputDeltaRps;

    private String summary;
}
