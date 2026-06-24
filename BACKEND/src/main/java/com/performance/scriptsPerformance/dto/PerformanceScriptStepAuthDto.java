package com.performance.scriptsPerformance.dto;

import com.performance.scriptsPerformance.entity.PerformanceScriptStepAuth;
import com.performance.scriptsPerformance.enums.AuthType;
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
public class PerformanceScriptStepAuthDto {

    private String id;
    private String stepId;
    private AuthType authType;
    private String headerName;
    private String prefix;

    public static PerformanceScriptStepAuthDto fromEntity(PerformanceScriptStepAuth auth) {
        if (auth == null) {
            return null;
        }
        return PerformanceScriptStepAuthDto.builder()
            .id(auth.getId())
            .stepId(auth.getStepId())
            .authType(auth.getAuthType())
            .headerName(auth.getHeaderName())
            .prefix(auth.getPrefix())
            .build();
    }
}
