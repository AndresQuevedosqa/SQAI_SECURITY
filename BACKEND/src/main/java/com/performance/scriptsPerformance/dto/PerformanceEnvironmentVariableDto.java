package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * DTO para una variable de ambiente (sin exponer valores secretos).
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class PerformanceEnvironmentVariableDto {
    private String id;
    private String variableName;
    // variableValue NO se expone si isSecret = true
    private String variableValue;
    private Boolean isSecret;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;

    /**
     * Factory method para crear desde entidad ocultando valores secretos.
     */
    public static PerformanceEnvironmentVariableDto fromEntity(com.performance.scriptsPerformance.entity.PerformanceEnvironmentVariable var) {
        if (var == null) {
            return null;
        }
        
        // Si es secreto, no exponer el valor
        String displayValue = var.getIsSecret() != null && var.getIsSecret() ? null : var.getVariableValue();
        
        return PerformanceEnvironmentVariableDto.builder()
            .id(var.getId())
            .variableName(var.getVariableName())
            .variableValue(displayValue)
            .isSecret(var.getIsSecret())
            .createdAt(var.getCreatedAt())
            .updatedAt(var.getUpdatedAt())
            .deletedAt(var.getDeletedAt())
            .build();
    }
}
