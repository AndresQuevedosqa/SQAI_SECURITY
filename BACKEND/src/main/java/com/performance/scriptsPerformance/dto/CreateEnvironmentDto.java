package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO para la creación de un ambiente (environment).
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class CreateEnvironmentDto {
    private String name;
    private String description;
    private String baseUrl;
}
