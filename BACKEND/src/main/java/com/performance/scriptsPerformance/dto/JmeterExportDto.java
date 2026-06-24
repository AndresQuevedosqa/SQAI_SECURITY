package com.performance.scriptsPerformance.dto;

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
public class JmeterExportDto {

    private String executionId;
    private String exportId;
    private String jmxFilePath;
    private String exportFormat;
    private LocalDateTime exportedAt;
}
