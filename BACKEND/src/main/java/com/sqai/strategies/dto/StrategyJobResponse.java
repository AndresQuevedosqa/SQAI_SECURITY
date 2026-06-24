package com.sqai.strategies.dto;

import lombok.Data;

@Data
public class StrategyJobResponse {
    private String jobId;
    private String status;
    private Integer progressPct;
    private String currentStage;
    private Long strategyId;
    private String errorMessage;
}