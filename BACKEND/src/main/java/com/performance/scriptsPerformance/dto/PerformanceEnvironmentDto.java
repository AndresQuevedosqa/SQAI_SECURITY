package com.performance.scriptsPerformance.dto;

import com.performance.scriptsPerformance.entity.PerformanceEnvironmentVariable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO para la respuesta de detalle de un ambiente.
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class PerformanceEnvironmentDto {
    private String id;
    private String name;
    private String description;
    private String baseUrl;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    
    // Relaciones
    private List<PerformanceEnvironmentVariableDto> variables;
}
