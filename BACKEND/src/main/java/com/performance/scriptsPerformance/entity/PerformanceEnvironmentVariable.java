package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Entidad que representa una variable dentro de un entorno.
 * Permite definir valores dinámicos que se inyectan en la ejecución de scripts.
 */
@Entity
@Table(name = "performance_environment_variable")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceEnvironmentVariable {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "environment_id", length = 36, nullable = false)
    private String environmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "environment_id", referencedColumnName = "id", insertable = false, updatable = false)
    private PerformanceEnvironment environment;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "variable_name", nullable = false)
    private String variableName;

    @Column(name = "variable_value", columnDefinition = "TEXT")
    private String variableValue;

    @Column(name = "is_secret")
    private Boolean isSecret;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
}
