package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import com.performance.scriptsPerformance.enums.ExecutionStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Entidad que representa la ejecución de un script de performance.
 * Almacena metadatos y métricas de cada ejecución.
 */
@Entity
@Table(name = "performance_execution")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceExecution {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "script_id", length = 36, nullable = false)
    private String scriptId;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "environment_id", length = 36)
    private String environmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ExecutionStatus status;

    @Column(name = "execution_mode")
    private String executionMode;

    @Column(name = "label")
    private String label;

    @Column(name = "triggered_by")
    private String triggeredBy;

    @Column(name = "total_requests")
    private Long totalRequests;

    @Column(name = "total_errors")
    private Long totalErrors;

    @Column(name = "avg_response_time_ms")
    private Long avgResponseTimeMs;

    @Column(name = "p95_response_time_ms")
    private Long p95ResponseTimeMs;

    @Column(name = "p99_response_time_ms")
    private Long p99ResponseTimeMs;

    @Column(name = "is_saved")
    private Boolean isSaved;

    @Column(name = "started_at")
    private LocalDateTime executionStartedAt;

    @Column(name = "ended_at")
    private LocalDateTime executionEndedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @OneToMany(mappedBy = "execution", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<PerformanceExecutionResult> results;

    @OneToMany(mappedBy = "execution", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<PerformanceExecutionJmeterExport> jmeterExports;

    @PrePersist
    @PreUpdate
    private void normalizeEnvironmentId() {
        if (environmentId != null && environmentId.isBlank()) {
            environmentId = null;
        }
    }
}
