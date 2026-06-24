package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO para la actualización de un ambiente.
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class UpdateEnvironmentDto {
    private String name;
    private String description;
    private String baseUrl;
}
