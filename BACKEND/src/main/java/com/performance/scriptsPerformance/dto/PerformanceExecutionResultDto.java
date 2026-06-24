package com.performance.scriptsPerformance.dto;

import com.performance.scriptsPerformance.entity.PerformanceExecutionResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceExecutionResultDto {
    
    private String id;
    private String executionId;
    private String stepId;
    private Integer stepOrder;
    private String requestMethod;
    private String requestUrl;
    private Integer responseStatusCode;
    private Long responseTimeMs;
    private String responseHeadersJson;
    private String responseBody;
    private String assertionResultsJson;
    private Boolean isSuccess;
    private String errorMessage;
    private LocalDateTime createdAt;
    private String resolvedVariablesJson;
    private String resolvedExtractorsJson;
    
    public static PerformanceExecutionResultDto fromEntity(PerformanceExecutionResult result) {
        if (result == null) {
            return null;
        }
        return PerformanceExecutionResultDto.builder()
                .id(result.getId())
                .executionId(result.getExecutionId())
                .stepId(result.getStepId())
                .stepOrder(result.getStepOrder())
                .requestMethod(result.getRequestMethod())
                .requestUrl(result.getRequestUrl())
                .responseStatusCode(result.getResponseStatusCode())
                .responseTimeMs(result.getResponseTimeMs())
                .responseHeadersJson(result.getResponseHeadersJson())
                .responseBody(result.getResponseBody())
                .assertionResultsJson(result.getAssertionResultsJson())
                .isSuccess(result.getIsSuccess())
                .errorMessage(result.getErrorMessage())
                .createdAt(result.getCreatedAt())
                .resolvedVariablesJson(result.getResolvedVariablesJson())
                .resolvedExtractorsJson(result.getResolvedExtractorsJson())
                .build();
    }
}
