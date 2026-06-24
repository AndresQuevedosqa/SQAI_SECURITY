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
public class InitiateCollectionExecutionDto {
    private String executionMode;
    private String environmentId;
    private String labelPrefix;
    private Boolean parallel;
    private List<String> scriptIds;
}
