package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.LocalDateTime;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonFormat;
/**
 * Entidad que representa una notificación dentro del sistema.
 * Esta entidad permite gestionar las notificaciones de manera estructurada, asegurando trazabilidad temporal, control de estado y clasificación por tipo
 * de evento dentro del sistema.
 */

@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "is_read", nullable = false)
    @Builder.Default
    private boolean isRead = false;

    public void setIsRead(boolean isRead) {
        this.isRead = isRead;
    }
    
    @Column(name = "notification_type", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private NotificationType notificationType;

    @Column(name = "test_execution_id", length = 36)
    private String testExecutionId;

    @Column(name = "test_automation_id", length = 36)
    private String testAutomationId;

    @Column(name = "execution_status", length = 20)
    @Enumerated(EnumType.STRING)
    private ExecutionStatus executionStatus;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    public enum NotificationType {
        TEST_EXECUTION, SYSTEM, ALERT
    }

    @JsonFormat(shape = JsonFormat.Shape.STRING)
    public enum ExecutionStatus {
        IN_PROGRESS, COMPLETED, FAILED, PENDING
    }

     @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }
}
