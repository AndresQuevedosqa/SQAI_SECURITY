package com.sqai.krakenassistant.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Catálogo global de acciones Kraken (GOV-10: sin organization_id — compartido entre orgs).
 */
@Entity
@Table(name = "kraken_action_catalog")
public class KrakenActionCatalog {

    // Ej: "ACT-001"
    @Id
    @Column(name = "action_id", length = 32, nullable = false)
    private String actionId;

    @Column(name = "action_label", length = 255, nullable = false)
    private String actionLabel;

    // Plantilla con placeholders {{nombre}} — D-T-P
    @Column(name = "action_pattern", length = 512, nullable = false)
    private String actionPattern;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // JSON Schema Draft-07 — D-T-P
    @Column(name = "parameters_schema", columnDefinition = "JSON")
    private String parametersSchema;

    // CSV normalizado: minúsculas, sin tildes — D-T-P
    @Column(name = "semantic_keywords", length = 512)
    private String semanticKeywords;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    // A-02: CHAR(36) — referencia al usuario que creó la acción
    @Column(name = "created_by", length = 36, nullable = false)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // A-02: CHAR(36) — referencia al usuario que modificó la acción
    @Column(name = "updated_by", length = 36)
    private String updatedBy;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    void onPersist() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public KrakenActionCatalog() {}

    public String getActionId() { return actionId; }
    public void setActionId(String actionId) { this.actionId = actionId; }

    public String getActionLabel() { return actionLabel; }
    public void setActionLabel(String actionLabel) { this.actionLabel = actionLabel; }

    public String getActionPattern() { return actionPattern; }
    public void setActionPattern(String actionPattern) { this.actionPattern = actionPattern; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getParametersSchema() { return parametersSchema; }
    public void setParametersSchema(String parametersSchema) { this.parametersSchema = parametersSchema; }

    public String getSemanticKeywords() { return semanticKeywords; }
    public void setSemanticKeywords(String semanticKeywords) { this.semanticKeywords = semanticKeywords; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}