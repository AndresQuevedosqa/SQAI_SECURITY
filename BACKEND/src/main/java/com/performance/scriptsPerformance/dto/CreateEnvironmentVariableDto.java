package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO para la creación de una variable de ambiente.
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class CreateEnvironmentVariableDto {
    private String variableName;
    private String variableValue;
    private Boolean isSecret;
}
