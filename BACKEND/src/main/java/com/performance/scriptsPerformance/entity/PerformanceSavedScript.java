package com.performance.scriptsPerformance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "performance_saved_script")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceSavedScript {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "script_id", length = 36, nullable = false)
    private String scriptId;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "is_finalized", nullable = false)
    private Boolean isFinalized;

    @Column(name = "variables_json", columnDefinition = "LONGTEXT")
    private String variablesJson;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "created_by")
    private String createdBy;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
