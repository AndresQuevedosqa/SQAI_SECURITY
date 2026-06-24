package com.sqai.strategies.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Entity(name = "KnowledgeRuleModel")
@Table(name = "knowledge_rule", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"code"})
})
public class KnowledgeRule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "knowledgeRule", cascade = CascadeType.ALL)
    private List<RiskAudit> audits;

    // Getters, setters, constructor vacío y completo
    public KnowledgeRule() {}

    public KnowledgeRule(String code, String description, LocalDateTime createdAt) {
        this.code = Objects.requireNonNull(code, "code must not be null");
        this.description = description;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getDescription() { return description; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<RiskAudit> getAudits() { return audits; }
}
