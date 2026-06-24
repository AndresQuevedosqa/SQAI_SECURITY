package com.sqai.strategies.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Data;

import java.util.Date;
import java.util.UUID;

@Entity
@Table(name = "strategy_generation_jobs")
@Data
public class StrategyGenerationJob {
    @Id
    @Column(length = 36)
    private String id;

    private String status;
    private String createdBy;
    private String orgId;
    private Integer progressPct;
    private String currentStage;
    private Long strategyId;

    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;

    @Temporal(TemporalType.TIMESTAMP)
    private Date completedAt;

    @PrePersist
    public void prePersist() {
        Date now = new Date();
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
        if (progressPct == null) {
            progressPct = 0;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = new Date();
    }
}