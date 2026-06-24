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
public class SmokeTestReportDto {

    @JsonProperty("script_id")
    private String scriptId;

    @JsonProperty("script_name")
    private String scriptName;

    @JsonProperty("execution_id")
    private String executionId;

    @JsonProperty("execution_mode")
    private String executionMode;

    @JsonProperty("status")
    private String status;

    @JsonProperty("started_at")
    private LocalDateTime startedAt;

    @JsonProperty("ended_at")
    private LocalDateTime endedAt;

    @JsonProperty("total_requests")
    private Long totalRequests;

    @JsonProperty("total_errors")
    private Long totalErrors;

    @JsonProperty("requests")
    private List<SmokeTestRequestResultDto> requests;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SmokeTestRequestResultDto {
        @JsonProperty("step_id")
        private String stepId;

        @JsonProperty("order")
        private Integer order;

        @JsonProperty("method")
        private String method;

        @JsonProperty("url")
        private String url;

        @JsonProperty("response_status_code")
        private Integer responseStatusCode;

        @JsonProperty("response_time_ms")
        private Long responseTimeMs;

        @JsonProperty("success")
        private Boolean success;

        @JsonProperty("error_message")
        private String errorMessage;
    }
}