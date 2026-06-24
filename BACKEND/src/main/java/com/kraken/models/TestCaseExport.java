package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "test_case_exports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TestCaseExport {

    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;

    @Column(name = "test_case_id", length = 100)
    private String testCaseId;

    @Column(name = "test_automation_id", length = 36)
    private String testAutomationId;

    /**
     * Sincroniza ambos identificadores para compatibilidad dual.
     */
    public void syncIds() {
        if (testCaseId != null && testAutomationId == null) {
            testAutomationId = testCaseId;
        }
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "connection_id", nullable = false)
    private IntegrationConnection connection;

    @Column(name = "external_id", length = 255)
    private String externalId;

    @Column(name = "provider_case_reference", length = 255)
    private String providerCaseReference;

    @Column(name = "export_status", nullable = false, length = 30)
    private String exportStatus;

    @Column(name = "error_detail", columnDefinition = "TEXT")
    private String errorDetail;

    @Column(name = "export_date", nullable = false)
    private LocalDateTime exportDate;

    @Column(name = "exported_by", nullable = false, length = 36)
    private String exportedBy;

    @Column(name = "organization_id", nullable = false, length = 36)
    private String organizationId;

    @Column(name = "execution_batch_id", nullable = false, length = 36)
    private String executionBatchId;

    @Column(name = "sprint_or_folder", nullable = false, length = 255)
    private String sprintOrFolder;

    @Column(name = "external_url", length = 500)
    private String externalUrl;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }
}
