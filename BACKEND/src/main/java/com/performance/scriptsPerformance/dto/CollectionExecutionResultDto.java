package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CollectionExecutionResultDto {
    private Integer totalRequested;
    private Integer totalStarted;
    private List<PerformanceExecutionDto> executions;
    private Map<String, String> failures;
}
