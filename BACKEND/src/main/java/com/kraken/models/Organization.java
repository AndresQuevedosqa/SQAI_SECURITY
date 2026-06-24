package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;
/**
 * Entidad que representa una organización dentro del sistema.
 * Esta entidad permite gestionar las organizaciones de manera estructurada, asegurando unicidad en sus identificadores y trazabilidad temporal.
 */

@Entity
@Table(name = "organizations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Organization {
    public Integer getActive() {
        return active;
    }
    public String getName() {
        return name;
    }
    public String getId() {
        return id;
    }

    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;

    @Column(nullable = false, length = 100, unique = true)
    private String name;

    @Column(nullable = false, length = 100, unique = true)
    private String slug;


    @Column(length = 255, nullable = true)
    private String description;

    /**
     * Estado de la organización: 1 (activo), 0 (inactivo).
     */
    @Column(name = "active", nullable = false)
    private Integer active = 1;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (slug == null || slug.isBlank()) {
            slug = generateSlug(name);
        }
    }

    private String generateSlug(String name) {
        return name.toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-");
    }
}