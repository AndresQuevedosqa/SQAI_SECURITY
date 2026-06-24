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
public class PerformanceTemplateDto {

    private String id;
    private String name;
    private String description;
    private String profile;
    private Integer virtualUsers;
    private Integer durationMinutes;
    private Integer rampUpSeconds;
    private Integer maxVirtualUsers;
    private String stagesDescription;
    private String defaultMethod;
    private String defaultPath;
}
