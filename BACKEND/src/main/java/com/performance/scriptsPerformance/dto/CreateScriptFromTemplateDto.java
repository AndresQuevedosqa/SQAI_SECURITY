package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateScriptFromTemplateDto {

    private String templateId;
    private String scriptName;
    private String urlBase;
    private String environmentId;
    private String collectionId;
}
