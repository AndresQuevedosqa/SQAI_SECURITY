package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Entidad que representa un paso HTTP dentro de un script.
 * Un script puede contener múltiples pasos que se ejecutan en orden.
 */
@Entity
@Table(name = "performance_script_step")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceScriptStep {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "script_id", length = 36, nullable = false)
    private String scriptId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "script_id", referencedColumnName = "id", insertable = false, updatable = false)
    private PerformanceScript script;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "method", nullable = false)
    private String method;

    @Column(name = "path", nullable = false, columnDefinition = "TEXT")
    private String path;

    @Column(name = "headers_json", columnDefinition = "JSON")
    private String headersJson;

    @Column(name = "query_params_json", columnDefinition = "JSON")
    private String queryParamsJson;

    @Column(name = "body_type")
    private String bodyType;

    @Column(name = "body", columnDefinition = "LONGTEXT")
    private String body;

    @Column(name = "enabled")
    private Boolean enabled;

    @Column(name = "pre_script", columnDefinition = "LONGTEXT")
    private String preScript;

    @Column(name = "post_script", columnDefinition = "LONGTEXT")
    private String postScript;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "updated_by")
    private String updatedBy;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @OneToOne(mappedBy = "step", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private PerformanceScriptStepAuth stepAuth;
}
