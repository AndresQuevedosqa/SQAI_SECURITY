package com.performance.scriptsPerformance.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.performance.scriptsPerformance.entity.PerformanceScriptVariable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ScriptVariableDto {
    private String id;
    @JsonProperty("script_id")
    @JsonAlias("scriptId")
    private String scriptId;
    @JsonProperty("step_id")
    @JsonAlias("stepId")
    private String stepId;
    private String key;
    private String value;
    private String scope;
    @JsonProperty("created_at")
    @JsonAlias("createdAt")
    private LocalDateTime createdAt;
    @JsonProperty("updated_at")
    @JsonAlias("updatedAt")
    private LocalDateTime updatedAt;

    public static ScriptVariableDto fromEntity(PerformanceScriptVariable entity) {
        return ScriptVariableDto.builder()
            .id(entity.getId())
            .scriptId(entity.getScriptId())
            .stepId(entity.getStepId())
            .key(entity.getKey())
            .value(entity.getValue())
            .scope(entity.getScope())
            .createdAt(entity.getCreatedAt())
            .updatedAt(entity.getUpdatedAt())
            .build();
    }
}
