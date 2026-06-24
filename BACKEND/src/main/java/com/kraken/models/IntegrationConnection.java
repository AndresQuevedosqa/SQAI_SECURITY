package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "integration_connections")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationConnection {

    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;

    @Column(name = "organization_id", nullable = false, length = 36)
    private String organizationId;

    @Column(name = "provider", nullable = false, length = 20)
    private String provider;

    @Column(name = "base_url", nullable = false, length = 500)
    private String baseUrl;

    @Column(name = "project", nullable = false, length = 255)
    private String project;

    @Column(name = "project_key", length = 50)
    private String projectKey;

    @Column(name = "environment", nullable = false, length = 10)
    private String environment;

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "credential_type", nullable = false, length = 20)
    private String credentialType;

    @Column(name = "encrypted_secret", nullable = false, columnDefinition = "TEXT")
    private String encryptedSecret;

    @Column(name = "iv", nullable = false, length = 64)
    private String iv;

    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private String status = "enabled";

    @Column(name = "active_key", insertable = false, updatable = false, length = 200)
    private String activeKey;

    @Column(name = "created_by", nullable = false, length = 36)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (status == null || status.isBlank()) {
            status = "enabled";
        }
    }
}
