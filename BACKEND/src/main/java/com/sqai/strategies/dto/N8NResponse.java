package com.sqai.strategies.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class N8NResponse {

    private Long analysisId;
    private Integer globalScore;
    private Boolean noRisksFound;
    private Boolean newKnowledgeWorthy;
    private List<String> inconsistentChunkIds;
    private List<RiskDto> risks;
    private List<SuggestedCaseDto> suggestedCases;

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RiskDto {
        private String name;
        private String description;
        private String impact;
        private String missingScenario;
        private List<String> categories;
        private String level;
        private Integer sortOrder;
        private Long violatedRuleId;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getImpact() { return impact; }
        public void setImpact(String impact) { this.impact = impact; }
        public String getMissingScenario() { return missingScenario; }
        public void setMissingScenario(String missingScenario) { this.missingScenario = missingScenario; }
        public List<String> getCategories() { return categories; }
        public void setCategories(List<String> categories) { this.categories = categories; }
        public String getLevel() { return level; }
        public void setLevel(String level) { this.level = level; }
        public Integer getSortOrder() { return sortOrder; }
        public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
        public Long getViolatedRuleId() { return violatedRuleId; }
        public void setViolatedRuleId(Long violatedRuleId) { this.violatedRuleId = violatedRuleId; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SuggestedCaseDto {
        private String title;
        private String description;
        private String origin;
        private Integer relatedRiskSortOrder;
        private String knowledgeChunkId;
        private boolean hasRncPrefix;

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getOrigin() { return origin; }
        public void setOrigin(String origin) { this.origin = origin; }
        public Integer getRelatedRiskSortOrder() { return relatedRiskSortOrder; }
        public void setRelatedRiskSortOrder(Integer relatedRiskSortOrder) { this.relatedRiskSortOrder = relatedRiskSortOrder; }
        public String getKnowledgeChunkId() { return knowledgeChunkId; }
        public void setKnowledgeChunkId(String knowledgeChunkId) { this.knowledgeChunkId = knowledgeChunkId; }
        public boolean isHasRncPrefix() { return hasRncPrefix; }
        public void setHasRncPrefix(boolean hasRncPrefix) { this.hasRncPrefix = hasRncPrefix; }
    }

    public Long getAnalysisId() { return analysisId; }
    public void setAnalysisId(Long analysisId) { this.analysisId = analysisId; }
    public Integer getGlobalScore() { return globalScore; }
    public void setGlobalScore(Integer globalScore) { this.globalScore = globalScore; }
    public Boolean getNoRisksFound() { return noRisksFound; }
    public void setNoRisksFound(Boolean noRisksFound) { this.noRisksFound = noRisksFound; }
    public Boolean getNewKnowledgeWorthy() { return newKnowledgeWorthy; }
    public void setNewKnowledgeWorthy(Boolean newKnowledgeWorthy) { this.newKnowledgeWorthy = newKnowledgeWorthy; }
    public List<String> getInconsistentChunkIds() { return inconsistentChunkIds; }
    public void setInconsistentChunkIds(List<String> inconsistentChunkIds) { this.inconsistentChunkIds = inconsistentChunkIds; }
    public List<RiskDto> getRisks() { return risks; }
    public void setRisks(List<RiskDto> risks) { this.risks = risks; }
    public List<SuggestedCaseDto> getSuggestedCases() { return suggestedCases; }
    public void setSuggestedCases(List<SuggestedCaseDto> suggestedCases) { this.suggestedCases = suggestedCases; }
}
