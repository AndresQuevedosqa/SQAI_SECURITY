package com.sqai.strategies.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.util.Date;

@Entity
@Table(name = "strategy_audit")
@Data
public class StrategyAudit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long strategyId;
    private String action;
    @Column(name = "audit_user")
    private String user;
    @Column(columnDefinition = "TEXT")
    private String details;
    @Temporal(TemporalType.TIMESTAMP)
    private Date timestamp;
}
