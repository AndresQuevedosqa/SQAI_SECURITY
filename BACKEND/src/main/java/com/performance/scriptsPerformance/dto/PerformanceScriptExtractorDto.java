package com.performance.scriptsPerformance.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.performance.scriptsPerformance.entity.PerformanceScriptExtractor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * DTO para representar un extractor de variables de respuesta.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class PerformanceScriptExtractorDto {
    private String id;
    @JsonAlias({"extractorName", "extractor_name"})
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
    @JsonProperty("created_at")
    @JsonAlias("createdAt")
    private LocalDateTime createdAt;
    @JsonProperty("updated_at")
    @JsonAlias("updatedAt")
    private LocalDateTime updatedAt;

    public static PerformanceScriptExtractorDto fromEntity(PerformanceScriptExtractor entity) {
        if (entity == null) return null;
        return PerformanceScriptExtractorDto.builder()
                .id(entity.getId())
                .name(entity.getName())
                .description(entity.getDescription())
                .extractorType(entity.getExtractorType())
                .sourceStepId(entity.getSourceStepId())
                .expression(entity.getExpression())
                .targetVariableName(entity.getTargetVariableName())
                .variableName(entity.getVariableName())
                .scope(entity.getScope())
                .source(entity.getSource())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
