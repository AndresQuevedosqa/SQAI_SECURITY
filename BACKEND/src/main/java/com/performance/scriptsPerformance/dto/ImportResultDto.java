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
public class ImportResultDto {
    
    private List<ImportedStepDto> importedSteps;
    private List<String> warnings;
    private List<String> omittedRequests;
    private int totalFound;
    private int totalImported;
    private int totalOmitted;
}
