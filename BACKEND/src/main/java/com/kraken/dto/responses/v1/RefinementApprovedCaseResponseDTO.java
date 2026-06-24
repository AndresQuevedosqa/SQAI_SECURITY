package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kraken.dto.requests.v1.RefinementApproveRequestDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefinementApprovedCaseResponseDTO {

    private Long id;

    @JsonProperty("organization_id")
    private String organizationId;

    @JsonProperty("user_input")
    private String userInput;

    @JsonProperty("refined_user_story")
    private String refinedUserStory;

    @JsonProperty("total_validations")
    private int totalValidations;

    @JsonProperty("total_passed")
    private int totalPassed;

    @JsonProperty("total_failed")
    private int totalFailed;

    @JsonProperty("pass_rate")
    private BigDecimal passRate;

    @Builder.Default
    private List<RefinementApproveRequestDTO.ValidationItem> passed = new ArrayList<>();

    @Builder.Default
    private List<RefinementApproveRequestDTO.ValidationItem> failed = new ArrayList<>();

    private boolean approved;

    @JsonProperty("username")
    private String approvedBy;

    @JsonProperty("username_id")
    private String approvedById;

    @JsonProperty("approved_at")
    private LocalDateTime approvedAt;

    private boolean exported;

    @JsonProperty("exported_by")
    private String exportedBy;

    @JsonProperty("exported_at")
    private LocalDateTime exportedAt;
}
