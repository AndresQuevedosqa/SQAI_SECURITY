package com.sqai.strategies.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class RiskActionRequest {

    @NotBlank
    @Pattern(regexp = "EDIT|DISCARD")
    private String action;

    private String name;
    private String description;
    private String impact;
    private String missingScenario;
    private String categories;
    private String level;
    private Long updatedBy;

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getImpact() { return impact; }
    public void setImpact(String impact) { this.impact = impact; }

    public String getMissingScenario() { return missingScenario; }
    public void setMissingScenario(String missingScenario) { this.missingScenario = missingScenario; }

    public String getCategories() { return categories; }
    public void setCategories(String categories) { this.categories = categories; }

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }

    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
}
