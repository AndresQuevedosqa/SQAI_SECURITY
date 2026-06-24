package com.kraken.dto.requests.v1;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefinementApproveRequestDTO {

    @JsonProperty("user_input")
    @JsonAlias({"userInput"})
    private String userInput;

    @JsonProperty("refined_user_story")
    @JsonAlias({"refinedUserStory"})
    private String refinedUserStory;

    @NotNull
    private Boolean success;

    @NotNull
    private Integer code;

    @Valid
    @NotNull
    @JsonProperty("validation_summary")
    @JsonAlias({"validationSummary"})
    private ValidationSummary validationSummary;

    @Builder.Default
    @NotNull
    private List<ValidationItem> passed = new ArrayList<>();

    @Builder.Default
    @NotNull
    private List<ValidationItem> failed = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ValidationSummary {
        @NotNull
        @JsonProperty("total_validations")
        @JsonAlias({"totalValidations"})
        private Integer totalValidations;

        @NotNull
        @JsonProperty("total_passed")
        @JsonAlias({"totalPassed"})
        private Integer totalPassed;

        @NotNull
        @JsonProperty("total_failed")
        @JsonAlias({"totalFailed"})
        private Integer totalFailed;

        @JsonProperty("pass_rate")
        @JsonAlias({"passRate"})
        private BigDecimal passRate;

        @JsonProperty("refined_user_story")
        @JsonAlias({"refinedUserStory"})
        private String refinedUserStory;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ValidationItem {
        @JsonProperty("validation_name")
        private String validationName;

        private String value;

        private String message;
    }
}
