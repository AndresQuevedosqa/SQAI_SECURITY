package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "knowledge_base_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KnowledgeBaseRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String sector;

    @Column(name = "service", length = 255)
    private String service;

    @Column(name = "flow", length = 500)
    private String flow;

    @Column(name = "title", length = 500)
    private String title;

    @Lob
    @Column(name = "description", columnDefinition = "LONGTEXT")
    private String description;

    @Column(name = "is_synced", nullable = false)
    private boolean isSynced = false;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;

    @Column(name = "test_standard_transversal", length = 255)
    private String testStandardTransversal;

    @Column(name = "output_type_format", length = 100)
    private String outputTypeFormat;

    @Lob
    @Column(name = "detail", columnDefinition = "LONGTEXT")
    private String detail;

    @Column(name = "test_type", length = 255)
    private String testType;

    @Column(name = "is_approve", nullable = false)
    private boolean isApprove = false;

    @Column(name = "approved_by", length = 36)
    private String approvedBy;

    @Column(name = "source_test_case_id", length = 100)
    private String sourceTestCaseId;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
