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
public class MetricsDto {

    private Long totalRequests;
    private Long totalErrors;
    private Double errorRate;
    private Long avgResponseTimeMs;
    private Long minResponseTimeMs;
    private Long maxResponseTimeMs;
    private Long p95ResponseTimeMs;
    private Long p99ResponseTimeMs;
    private Double throughputRps;
}
