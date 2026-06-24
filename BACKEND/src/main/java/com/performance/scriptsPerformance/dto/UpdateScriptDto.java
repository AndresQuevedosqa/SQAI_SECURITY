package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO para la actualización de un script existente.
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class UpdateScriptDto {
    private String name;
    private String description;
    private String method;
    private String url;
    private String scriptType;
    private Boolean testMode;
    private String environmentId;
    private String collectionId;
}
