package com.kraken.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "refinement_approved_cases")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefinementApprovedCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false, length = 36)
    private String organizationId;

    @Column(name = "approved", nullable = false)
    @Builder.Default
    private boolean approved = true;

    @Column(name = "approved_by", nullable = false, length = 36)
    private String approvedBy;

    @Column(name = "approved_at", nullable = false)
    private LocalDateTime approvedAt;

    @Column(name = "exported", nullable = false)
    @Builder.Default
    private boolean exported = false;

    @Column(name = "exported_by", length = 36)
    private String exportedBy;

    @Column(name = "exported_at")
    private LocalDateTime exportedAt;

    @Column(name = "success", nullable = false)
    private boolean success;

    @Column(name = "response_code", nullable = false)
    private int responseCode;

    @Column(name = "total_validations", nullable = false)
    private int totalValidations;

    @Column(name = "total_passed", nullable = false)
    private int totalPassed;

    @Column(name = "total_failed", nullable = false)
    private int totalFailed;

    @Column(name = "pass_rate", precision = 5, scale = 2)
    private BigDecimal passRate;

    @Column(name = "user_input", columnDefinition = "TEXT")
    private String userInput;

    @Column(name = "refined_user_story", columnDefinition = "TEXT")
    private String refinedUserStory;

    @Column(name = "passed_json", nullable = false, columnDefinition = "LONGTEXT")
    private String passedJson;

    @Column(name = "failed_json", nullable = false, columnDefinition = "LONGTEXT")
    private String failedJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (approvedAt == null) {
            approvedAt = now;
        }
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
