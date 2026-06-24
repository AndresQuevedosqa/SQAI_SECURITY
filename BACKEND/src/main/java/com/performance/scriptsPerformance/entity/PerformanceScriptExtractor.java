package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Entidad que representa un extractor de variables.
 * Permite extraer valores de respuestas para usarlos en pasos posteriores.
 */
@Entity
@Table(name = "performance_script_extractor")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceScriptExtractor {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "script_id", length = 36, nullable = false)
    private String scriptId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "script_id", referencedColumnName = "id", insertable = false, updatable = false)
    private PerformanceScript script;

    @Column(name = "step_id", length = 36)
    private String stepId;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "extractor_type", nullable = false)
    private String extractorType;

    @Column(name = "source_step_id", length = 36)
    private String sourceStepId;

    @Column(name = "expression", columnDefinition = "TEXT")
    private String expression;

    @Column(name = "target_variable_name", nullable = false)
    private String targetVariableName;

    // Compatibilidad con esquemas legacy donde esta columna sigue como NOT NULL.
    @Column(name = "variable_name")
    private String variableName;

    // Compatibilidad con esquemas legacy donde esta columna sigue como NOT NULL.
    @Column(name = "source_path")
    private String sourcePath;

    @Column(name = "scope", length = 20)
    private String scope;

    @Column(name = "source", length = 30)
    private String source;

    @Column(name = "is_global")
    private Boolean isGlobal;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @PrePersist
    @PreUpdate
    private void syncLegacyColumns() {
        if ((variableName == null || variableName.isBlank()) && targetVariableName != null && !targetVariableName.isBlank()) {
            variableName = targetVariableName;
        }
        if ((sourcePath == null || sourcePath.isBlank()) && expression != null && !expression.isBlank()) {
            sourcePath = expression;
        }
        if (isGlobal == null) {
            isGlobal = Boolean.FALSE;
        }
        if (scope == null || scope.isBlank()) {
            scope = "LOCAL";
        } else {
            scope = scope.trim().toUpperCase();
        }
        if (source == null || source.isBlank()) {
            source = "BODY_JSONPATH";
        } else {
            source = source.trim().toUpperCase();
        }
    }
}
