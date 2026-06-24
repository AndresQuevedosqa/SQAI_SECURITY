package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO para la creación de un nuevo script.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateScriptDto {
    private String name;
    private String description;
    private String method;
    private String url;
    private String scriptType;
    private Boolean testMode;
    private String environmentId;
    private String collectionId;
}
