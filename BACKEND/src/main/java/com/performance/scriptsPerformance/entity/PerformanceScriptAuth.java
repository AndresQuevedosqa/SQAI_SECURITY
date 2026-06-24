package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import com.performance.scriptsPerformance.enums.AuthType;

import java.time.LocalDateTime;

/**
 * Entidad que representa la configuración de autenticación de un script.
 * Relación 1:1 con PerformanceScript.
 */
@Entity
@Table(name = "performance_script_auth")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceScriptAuth {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "script_id", length = 36, nullable = false, unique = true)
    private String scriptId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "script_id", referencedColumnName = "id", insertable = false, updatable = false)
    private PerformanceScript script;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_type", nullable = false)
    private AuthType authType;

    @Column(name = "auth_value_encrypted", columnDefinition = "LONGTEXT")
    private String authValueEncrypted;

    @Column(name = "header_name")
    private String headerName;

    @Column(name = "prefix")
    private String prefix;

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
}
