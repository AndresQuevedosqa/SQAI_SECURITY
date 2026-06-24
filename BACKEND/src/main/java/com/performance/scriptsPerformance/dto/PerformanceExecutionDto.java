package com.performance.scriptsPerformance.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.performance.scriptsPerformance.entity.PerformanceExecution;
import com.performance.scriptsPerformance.enums.ExecutionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceExecutionDto {
    
    private String id;
    private String scriptId;
    private String organizationId;
    private String environmentId;
    private ExecutionStatus status;
    private String triggeredBy;
    private Long totalRequests;
    private Long totalErrors;
    private Long avgResponseTimeMs;
    private Long p95ResponseTimeMs;
    private Long p99ResponseTimeMs;
    private Boolean isSaved;
    private String label;
    private LocalDateTime executionStartedAt;
    private LocalDateTime executionEndedAt;
    private LocalDateTime createdAt;
    private ExecutionRequestSnapshotDto request;
    private List<ExecutionVariableSnapshotDto> variables;

    @JsonProperty("data_files")
    private List<Map<String, Object>> dataFiles;
    
    public static PerformanceExecutionDto fromEntity(PerformanceExecution execution) {
        if (execution == null) {
            return null;
        }
        return PerformanceExecutionDto.builder()
                .id(execution.getId())
                .scriptId(execution.getScriptId())
                .organizationId(execution.getOrganizationId())
                .environmentId(execution.getEnvironmentId())
                .status(execution.getStatus())
                .triggeredBy(execution.getTriggeredBy())
                .totalRequests(execution.getTotalRequests())
                .totalErrors(execution.getTotalErrors())
                .avgResponseTimeMs(execution.getAvgResponseTimeMs())
                .p95ResponseTimeMs(execution.getP95ResponseTimeMs())
                .p99ResponseTimeMs(execution.getP99ResponseTimeMs())
                .isSaved(execution.getIsSaved())
                .label(execution.getLabel())
                .executionStartedAt(execution.getExecutionStartedAt())
                .executionEndedAt(execution.getExecutionEndedAt())
                .createdAt(execution.getCreatedAt())
                .build();
    }
}
