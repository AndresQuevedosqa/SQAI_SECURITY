package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Entidad que representa un script post-request (ejecución posterior).
 * Se ejecuta después de los pasos HTTP del script.
 */
@Entity
@Table(name = "performance_script_post_script")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceScriptPostScript {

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

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "script_content", columnDefinition = "LONGTEXT", nullable = false)
    private String scriptContent;

    @Column(name = "language", nullable = false)
    private String language;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
}
