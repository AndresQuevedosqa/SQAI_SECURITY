package com.kraken.dto.responses.v1;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserStoryStructureValidationResponseDTO {
    private boolean success;
    private int code;
    private String message;

    private boolean standardFormat;
    private boolean hasAcceptanceCriteria;
    private int acceptanceCriteriaCount;
    private boolean readyForRefinement;

    private List<String> missingFields;
    private List<String> detectedKeywords;

    private String extractedRole;
    private String extractedNeed;
    private String extractedBenefit;
}
