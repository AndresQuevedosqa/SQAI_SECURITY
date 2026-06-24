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
public class ScriptExecutionSyncResponseDto {

    private String executionId;
    private String scriptId;
    private Integer statusCode;
    private Boolean success;
    private Long totalRequests;
    private Long totalErrors;
    private List<PerformanceExecutionResultDto> requests;
}
