package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;
import java.util.UUID;
/**
 * Entidad que representa una automatización de pruebas dentro del sistema.
 * Esta entidad permite gestionar las automatizaciones de pruebas de manera estructurada,
 * asegurando trazabilidad temporal, control de resultados y clasificación por tipo de ejecución.
 */

@Entity
@Table(name = "test_automations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@SQLRestriction("deleted_at IS NULL")
public class TestAutomation {

    public enum TestAutomationType {
        WEB, API, MIXED
    }
    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 255)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User user;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by", nullable = false)
    private User userUpd;

    @Column(name = "failed", nullable = false)
    @Builder.Default
    private int failed = 0;

    @Column(name = "passed", nullable = false)
    @Builder.Default
    private int passed = 0;

    @Column(name = "total", nullable = false)
    @Builder.Default
    private int total = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private TestAutomationType type;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "library_view_id", nullable = false)
    private LibraryView libraryView;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "library_application_id", nullable = false)
    private LibraryApplication libraryApplication;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        // type = TestAutomationType.WEB;
    }
}
