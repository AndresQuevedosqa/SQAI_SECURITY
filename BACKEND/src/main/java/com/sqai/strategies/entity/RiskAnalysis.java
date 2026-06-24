package com.sqai.strategies.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "risk_analysis")
public class RiskAnalysis {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long orgId;

    @Column(nullable = false)
    private String context;

    @Column(nullable = false)
    private Integer globalScore;

    @Column(columnDefinition = "json")
    private String inputDocuments;

    @Column
    private Long clientId;

    @Column
    private Long productId;

    @Column
    private Long moduleId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private Long createdBy;

    @Column
    private String status;

    @Column(columnDefinition = "text")
    private String result;

    @Column(columnDefinition = "text")
    private String errorMessage;

    @Column(name = "knowledge_alert", nullable = false)
    private Boolean knowledgeAlert = false;

    @Column(name = "coverage_total")
    private Integer coverageTotal;

    @Column(name = "coverage_covered")
    private Integer coverageCovered;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getOrgId() { return orgId; }
    public void setOrgId(Long orgId) { this.orgId = orgId; }

    public String getContext() { return context; }
    public void setContext(String context) { this.context = context; }

    public Integer getGlobalScore() { return globalScore; }
    public void setGlobalScore(Integer globalScore) { this.globalScore = globalScore; }

    public String getInputDocuments() { return inputDocuments; }
    public void setInputDocuments(String inputDocuments) { this.inputDocuments = inputDocuments; }

    public Long getClientId() { return clientId; }
    public void setClientId(Long clientId) { this.clientId = clientId; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public Long getModuleId() { return moduleId; }
    public void setModuleId(Long moduleId) { this.moduleId = moduleId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public Boolean getKnowledgeAlert() { return knowledgeAlert; }
    public void setKnowledgeAlert(Boolean knowledgeAlert) { this.knowledgeAlert = knowledgeAlert; }

    public Integer getCoverageTotal() { return coverageTotal; }
    public void setCoverageTotal(Integer coverageTotal) { this.coverageTotal = coverageTotal; }

    public Integer getCoverageCovered() { return coverageCovered; }
    public void setCoverageCovered(Integer coverageCovered) { this.coverageCovered = coverageCovered; }
}
