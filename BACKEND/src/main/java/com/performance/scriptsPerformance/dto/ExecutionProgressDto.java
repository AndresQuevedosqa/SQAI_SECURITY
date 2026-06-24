package com.performance.scriptsPerformance.dto;

import com.performance.scriptsPerformance.enums.ExecutionStatus;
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
public class ExecutionProgressDto {
    
    private String executionId;
    private ExecutionStatus status;
    private Long totalRequests;
    private Long totalErrors;
    private Long avgResponseTimeMs;
    private Double errorRate; // porcentaje de errores
    private Long activeUsers;
    private String message;
}
