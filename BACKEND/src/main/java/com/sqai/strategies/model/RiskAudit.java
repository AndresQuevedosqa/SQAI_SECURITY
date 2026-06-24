package com.sqai.strategies.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "risk_audit")
public class RiskAudit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "knowledge_rule_id", nullable = false)
    private KnowledgeRule knowledgeRule;

    @Column(nullable = false)
    private String action;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    // Getters, setters, constructor vacío y completo
    public RiskAudit() {}

    public RiskAudit(KnowledgeRule knowledgeRule, String action, LocalDateTime timestamp) {
        this.knowledgeRule = Objects.requireNonNull(knowledgeRule, "knowledgeRule must not be null");
        this.action = action;
        this.timestamp = timestamp;
    }

    public Long getId() { return id; }
    public KnowledgeRule getKnowledgeRule() { return knowledgeRule; }
    public String getAction() { return action; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
