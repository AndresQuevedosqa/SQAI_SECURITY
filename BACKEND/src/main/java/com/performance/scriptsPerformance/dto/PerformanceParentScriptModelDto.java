package com.performance.scriptsPerformance.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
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
public class PerformanceParentScriptModelDto {

    @JsonProperty("requests")
    @JsonAlias("steps")
    private List<PerformanceScriptStepDto> requests;

    @JsonProperty("variables")
    private List<ScriptVariableDto> variables;

    @JsonProperty("data_files")
    private List<String> dataFiles;

    @JsonProperty("protocol")
    private String protocol;
}
