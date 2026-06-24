package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
/**
 * Entidad que representa una ejecución de self-healing dentro del sistema.
 * Registra el historial de cambios aplicados por el mecanismo de self-healing
 * durante la ejecución de pruebas automatizadas, incluyendo los locators
 * originales y los locators corregidos aplicados exitosamente.
 */
@Entity
@Table(name = "self_healing_executions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SelfHealingExecution {

    public enum SelfHealingStatus {
        PENDING, HEALED, PARTIAL, FAILED
    }

    @Id
    @Column(name = "id", columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private SelfHealingStatus status;

    @CreationTimestamp
    @Column(name = "executed_at", nullable = false, updatable = false)
    private LocalDateTime executedAt;

    @Column(name = "report", columnDefinition = "LONGTEXT")
    private String report;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "locators_old", columnDefinition = "JSON")
    private List<String> locatorsOld;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "locators_new", columnDefinition = "JSON")
    private List<String> locatorsNew;

    @Column(name = "execution_id", nullable = false, length = 36)
    private String executionId;

    @Column(name = "test_automation_execution_id", length = 36)
    private String testAutomationExecutionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "execution_id", referencedColumnName = "id", insertable = false, updatable = false)
    private TestAutomation testAutomation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_automation_execution_id", referencedColumnName = "id", insertable = false, updatable = false)
    private TestAutomationExecution testAutomationExecution;

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (status == null) {
            status = SelfHealingStatus.PENDING;
        }
        this.executedAt = LocalDateTime.now();
    }
}
