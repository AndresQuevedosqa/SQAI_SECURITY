package com.performance.scriptsPerformance.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@Builder
public class CreateExtractorDto {
    private String name;
    private String description;
    @JsonProperty("extractor_type")
    @JsonAlias("extractorType")
    private String extractorType;
    @JsonProperty("source_step_id")
    @JsonAlias("sourceStepId")
    private String sourceStepId;
    private String expression;
    @JsonProperty("target_variable_name")
    @JsonAlias("targetVariableName")
    private String targetVariableName;
    @JsonAlias({"variable_name", "variableName"})
    private String variableName;
    private String scope;
    private String source;
}
