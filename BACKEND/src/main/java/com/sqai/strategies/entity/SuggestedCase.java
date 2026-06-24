package com.sqai.strategies.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "suggested_case")
public class SuggestedCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "analysis_id", nullable = false)
    private Long analysisId;

    @Column(name = "risk_item_id")
    private Long riskItemId;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(name = "has_rnc_prefix", nullable = false)
    private boolean hasRncPrefix;

    @Column(nullable = false, length = 30)
    private String origin;

    @Column(name = "knowledge_rule_id")
    private Long knowledgeRuleId;

    @Column(name = "knowledge_chunk_id", length = 100)
    private String knowledgeChunkId;

    @Column(name = "inconsistent_source", nullable = false)
    private boolean inconsistentSource;

    @Column(nullable = false)
    private String status;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "incorporated_tc_id")
    private Long incorporatedTcId;

    @Column(name = "incorporated_tc_random_id", length = 100)
    private String incorporatedTcRandomId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getAnalysisId() { return analysisId; }
    public void setAnalysisId(Long analysisId) { this.analysisId = analysisId; }

    public Long getRiskItemId() { return riskItemId; }
    public void setRiskItemId(Long riskItemId) { this.riskItemId = riskItemId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isHasRncPrefix() { return hasRncPrefix; }
    public void setHasRncPrefix(boolean hasRncPrefix) { this.hasRncPrefix = hasRncPrefix; }

    public String getOrigin() { return origin; }
    public void setOrigin(String origin) { this.origin = origin; }

    public Long getKnowledgeRuleId() { return knowledgeRuleId; }
    public void setKnowledgeRuleId(Long knowledgeRuleId) { this.knowledgeRuleId = knowledgeRuleId; }

    public String getKnowledgeChunkId() { return knowledgeChunkId; }
    public void setKnowledgeChunkId(String knowledgeChunkId) { this.knowledgeChunkId = knowledgeChunkId; }

    public boolean isInconsistentSource() { return inconsistentSource; }
    public void setInconsistentSource(boolean inconsistentSource) { this.inconsistentSource = inconsistentSource; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }

    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }

    public Long getIncorporatedTcId() { return incorporatedTcId; }
    public void setIncorporatedTcId(Long incorporatedTcId) { this.incorporatedTcId = incorporatedTcId; }

    public String getIncorporatedTcRandomId() { return incorporatedTcRandomId; }
    public void setIncorporatedTcRandomId(String incorporatedTcRandomId) { this.incorporatedTcRandomId = incorporatedTcRandomId; }
}
