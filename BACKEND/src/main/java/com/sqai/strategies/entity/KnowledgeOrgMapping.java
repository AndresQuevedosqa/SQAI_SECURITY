package com.sqai.strategies.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "knowledge_org_mapping")
public class KnowledgeOrgMapping {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "kraken_org_uuid", nullable = false, unique = true, length = 36)
    private String krakenOrgUuid;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getKrakenOrgUuid() { return krakenOrgUuid; }
    public void setKrakenOrgUuid(String krakenOrgUuid) { this.krakenOrgUuid = krakenOrgUuid; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
