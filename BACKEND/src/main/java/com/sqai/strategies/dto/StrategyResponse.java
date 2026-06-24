package com.sqai.strategies.dto;

import lombok.Data;
import java.util.Date;

@Data
public class StrategyResponse {
    private Long id;
    private String status;
    private Integer version;
    private String createdBy;
    private String orgId;
    private String inputText;
    private String systemType;
    private String stack;
    private String[] nfrs;
    private String[] constraints;
    private String output; // Cambiado a String para tests
    private Date createdAt;
    private Date updatedAt;
    private Date reviewedAt;
    private String reviewedBy;
    private String rejectionComment;
    private Integer coveragePct;
    private Boolean coverageWarning;
    private Boolean reviewOverdue;
}
