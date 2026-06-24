package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JmeterTestPlanDto {

    private String executionId;
    private String scriptId;
    private String scriptName;

    private Integer users;
    private Integer rampUpSeconds;
    private Integer durationSeconds;

    private String baseUrl;
    private Map<String, String> authHeaders;
    private Map<String, String> proxySettings;

    private List<String> warnings;
    private List<JmeterHttpSamplerDto> samplers;
}
