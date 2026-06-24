package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class SelfHealingEventDetailResponseDTO {
    private String status;
    private String locatorOld;
    private String locatorNew;
    private Integer score;
    private String strategy;
    private String source;
    private LocalDateTime createdAt;
}