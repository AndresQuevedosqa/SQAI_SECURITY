package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class UserStoryInvestResponseDTO {
    private boolean success;
    private int code;
    private ValidationSummary validationSummary;
    private List<ValidationItem> passed;
    private List<ValidationItem> failed;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class ValidationSummary {
        private int totalValidations;
        private int totalPassed;
        private int totalFailed;
        private double passRate;
        private String originalUserStory;
        private String refinedUserStory;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class ValidationItem {
        private String validationName;
        private String value;
        private String message;
    }
}
