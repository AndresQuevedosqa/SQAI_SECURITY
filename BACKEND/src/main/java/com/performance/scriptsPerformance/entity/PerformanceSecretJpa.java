package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Entidad que representa un secreto almacenado de forma encriptada.
 * Permite reutilizar valores sensibles en múltiples scripts.
 */
@Entity
@Table(name = "performance_secret")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceSecretJpa {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "alias", nullable = false)
    private String alias;

    @Column(name = "description")
    private String description;

    @Column(name = "secret_value_encrypted", columnDefinition = "LONGTEXT", nullable = false)
    private String secretValueEncrypted;

    @Column(name = "secret_type", nullable = false)
    private String secretType;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive;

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
}
