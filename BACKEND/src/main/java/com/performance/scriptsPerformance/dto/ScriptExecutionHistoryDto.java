package com.performance.scriptsPerformance.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScriptExecutionHistoryDto {

    @JsonProperty("script_id")
    private String scriptId;

    @JsonProperty("script_name")
    private String scriptName;

    @JsonProperty("parent_executions")
    private List<ExecutionHistoryEntryDto> parentExecutions;

    @JsonProperty("child_scripts")
    private List<ChildScriptExecutionHistoryDto> childScripts;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ChildScriptExecutionHistoryDto {
        @JsonProperty("script_id")
        private String scriptId;

        @JsonProperty("script_name")
        private String scriptName;

        @JsonProperty("executions")
        private List<ExecutionHistoryEntryDto> executions;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ExecutionHistoryEntryDto {
        @JsonProperty("execution_id")
        private String executionId;

        @JsonProperty("label")
        private String label;

        @JsonProperty("execution_mode")
        private String executionMode;

        @JsonProperty("status")
        private String status;

        @JsonProperty("started_at")
        private LocalDateTime startedAt;

        @JsonProperty("ended_at")
        private LocalDateTime endedAt;

        @JsonProperty("created_at")
        private LocalDateTime createdAt;

        @JsonProperty("created_by_name")
        private String createdByName;

        // Punto 4: campos adicionales del historial
        @JsonProperty("total_requests")
        private Long totalRequests;

        @JsonProperty("total_errors")
        private Long totalErrors;

        @JsonProperty("avg_response_time_ms")
        private Long avgResponseTimeMs;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ExecutionResultDetailDto {
        @JsonProperty("execution_id")
        private String executionId;

        @JsonProperty("step_order")
        private Integer stepOrder;

        @JsonProperty("request_url")
        private String requestUrl;

        @JsonProperty("status_code")
        private Integer statusCode;

        @JsonProperty("status_response")
        private String statusResponse;

        @JsonProperty("response_time_ms")
        private Long responseTimeMs;

        @JsonProperty("error_message")
        private String errorMessage;

        @JsonProperty("response_body")
        private String responseBody;
    }
}