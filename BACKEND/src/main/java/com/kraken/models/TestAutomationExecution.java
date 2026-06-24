package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Entidad que representa una ejecución de automatización de pruebas dentro del
 * sistema.
 * Esta entidad permite gestionar las automatizaciones de pruebas estructuradas,
 * asegurando trazabilidad, control de estado y almacenamiento de resultados y
 * reportes.
 */

@Entity
@Table(name = "test_automation_executions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TestAutomationExecution {

    public enum ExecutionStatus {
        PENDING, RUNNING, PAUSED_WAITING_SELECTION, PASSED, FAILED, ERROR, SKIPPED, CANCELED
    }

    public boolean isFinalized() {
        return "FINISHED".equalsIgnoreCase(String.valueOf(status))
                || "CANCELED".equalsIgnoreCase(String.valueOf(status));
    }

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExecutionStatus status;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "created_by", nullable = false)
    private String createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_automation_id", nullable = false)
    private TestAutomation testAutomation;

    @Column(name = "environment_test", length = 100)
    private String environmentTest;

    @Column(columnDefinition = "LONGTEXT")
    private String logs;

    @Column(columnDefinition = "LONGTEXT")
    private String report;

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (status == null) {
            status = ExecutionStatus.PENDING;
        }
        this.createdAt = LocalDateTime.now();
    }

}
