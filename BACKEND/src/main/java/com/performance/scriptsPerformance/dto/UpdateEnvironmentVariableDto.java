package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO para la actualización de una variable de ambiente.
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class UpdateEnvironmentVariableDto {
    private String variableValue;
    private Boolean isSecret;
}
