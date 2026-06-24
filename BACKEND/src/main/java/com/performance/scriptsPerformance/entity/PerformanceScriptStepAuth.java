package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import com.performance.scriptsPerformance.enums.AuthType;

import java.time.LocalDateTime;

/**
 * Entidad que representa una autenticación override a nivel de paso.
 * Permite especificar autenticación diferente para un paso específico.
 */
@Entity
@Table(name = "performance_script_step_auth")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceScriptStepAuth {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "step_id", length = 36, nullable = false, unique = true)
    private String stepId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "step_id", referencedColumnName = "id", insertable = false, updatable = false)
    private PerformanceScriptStep step;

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
