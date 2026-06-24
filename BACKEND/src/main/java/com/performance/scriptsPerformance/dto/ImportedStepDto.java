package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImportedStepDto {

    private String name;
    private String method;
    private String path;
    private String headersJson;
    private String queryParamsJson;
    private String body;
    private String bodyType;
    private Integer stepOrder;
    private List<ImportedAssertionDto> assertions;
    private List<ImportedExtractorDto> extractors;
}
