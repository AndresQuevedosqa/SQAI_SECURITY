package com.sqai.strategies.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.util.Date;

@Entity
@Table(name = "strategy_versions")
@Data
public class StrategyVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long strategyId;
    private Integer version;
    private String status;
    private String createdBy;
    private String orgId;

    @Column(columnDefinition = "TEXT")
    private String inputText;
    private String systemType;
    private String stack;

    @Column(columnDefinition = "TEXT")
    private String nfrs;

    @Column(columnDefinition = "TEXT")
    private String constraints;

    @Column(columnDefinition = "TEXT")
    private String output;

    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;

    @Temporal(TemporalType.TIMESTAMP)
    private Date reviewedAt;

    private String reviewedBy;

    @Column(columnDefinition = "TEXT")
    private String rejectionComment;

    private Boolean archived;
}
