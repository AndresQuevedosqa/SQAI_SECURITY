package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "export_audit_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExportAuditLog {

    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @Column(name = "organization_id", nullable = false, length = 36)
    private String organizationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "connection_id", nullable = false)
    private IntegrationConnection connection;

    @Column(name = "sprint_or_folder", nullable = false, length = 255)
    private String sprintOrFolder;

    @Column(name = "cases_count", nullable = false)
    private Integer casesCount;

    @Column(name = "cases_success", nullable = false)
    @Builder.Default
    private Integer casesSuccess = 0;

    @Column(name = "cases_failed", nullable = false)
    @Builder.Default
    private Integer casesFailed = 0;

    @Column(name = "operation_status", nullable = false, length = 20)
    private String operationStatus;

    @Column(name = "execution_batch_id", nullable = false, length = 36)
    private String executionBatchId;

    @Column(name = "error_code", length = 100)
    private String errorCode;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (timestamp == null) {
            timestamp = LocalDateTime.now();
        }
    }
}
