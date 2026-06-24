package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@Builder
public class CreateStepDto {
    private Integer stepOrder;
    private String name;
    private String description;
    private String method;
    private String path;
    private String headersJson;
    private String queryParamsJson;
    private String bodyType;
    private String body;
    private Boolean enabled;
    private String preScript;
    private String postScript;
}
