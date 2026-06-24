package com.kraken.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "self_healing_event")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SelfHealingEvent {

    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;

    @Column(name = "execution_id", nullable = false, length = 36)
    private String executionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "execution_id", referencedColumnName = "id", insertable = false, updatable = false)
    private TestAutomationExecution execution;

    @Column(name = "script_id", nullable = false, length = 36)
    private String scriptId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "script_id", referencedColumnName = "id", insertable = false, updatable = false)
    private TestAutomation script;

    @Column(name = "script_name", nullable = false, length = 255)
    private String scriptName;

    @Column(name = "locator_old", nullable = false, columnDefinition = "TEXT")
    private String locatorOld;

    @Column(name = "locator_new", nullable = false, columnDefinition = "TEXT")
    private String locatorNew;

    @Column(name = "score", nullable = false)
    private Integer score;

    @Column(name = "strategy", nullable = false, length = 50)
    private String strategy;

    @Column(name = "source", nullable = false, length = 20)
    private String source;

    @Column(name = "event_status", nullable = false, length = 30)
    private String eventStatus;

    @Column(name = "organization_id", nullable = false, length = 36)
    private String organizationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Organization organization;

    @Column(name = "application_id", nullable = false, length = 36)
    private String applicationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "application_id", referencedColumnName = "id", insertable = false, updatable = false)
    private LibraryApplication application;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }
}