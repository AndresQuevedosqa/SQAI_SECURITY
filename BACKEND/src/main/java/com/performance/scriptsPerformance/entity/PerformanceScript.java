package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import com.performance.scriptsPerformance.enums.ScriptStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Entidad que representa un script de performance (análogo a una request en Postman).
 * Contiene la configuración base y metadatos del script.
 */
@Entity
@Table(name = "performance_script")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceScript {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "collection_id", length = 36, nullable = false)
    private String collectionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "collection_id", referencedColumnName = "id", insertable = false, updatable = false)
    private PerformanceCollection collection;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "method")
    private String method;

    @Column(name = "url", columnDefinition = "TEXT")
    private String url;

    @Column(name = "script_type")
    private String scriptType;

    @Column(name = "test_mode")
    private Boolean testMode;

    @Column(name = "environment_id", length = 36)
    private String environmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private ScriptStatus status;

    @Column(name = "version")
    private Integer version;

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

    @OneToOne(mappedBy = "script", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private PerformanceScriptAuth auth;

    @OneToOne(mappedBy = "script", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private PerformanceScriptProxy proxy;

    @OneToOne(mappedBy = "script", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private PerformanceScriptHttpConfig httpConfig;

    @OneToMany(mappedBy = "script", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<PerformanceScriptStep> steps;

    @OneToMany(mappedBy = "script", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<PerformanceScriptExtractor> extractors;

    @OneToMany(mappedBy = "script", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<PerformanceScriptAssertion> assertions;

    @OneToMany(mappedBy = "script", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<PerformanceScriptPreScript> preScripts;

    @OneToMany(mappedBy = "script", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<PerformanceScriptPostScript> postScripts;
}
