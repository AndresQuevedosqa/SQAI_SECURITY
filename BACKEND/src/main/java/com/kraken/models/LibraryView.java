package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;
/**
 * Entidad que representa una vista dentro de la librería del sistema.
 * Esta entidad permite gestionar las vistas de librería, asegurando que cada vista esté vinculada a una aplicación y pueda organizar objetos de manera estructurada.
 */

@Entity
@Table(name = "library_views")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LibraryView {

    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;

    @Column(nullable = false, length = 100)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "library_application_id", referencedColumnName = "id")
    private LibraryApplication libraryApplication;
    // @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"}) 

    // @Column(name = "created_at", nullable = false, updatable = false)
    // @Builder.Default
    // private LocalDateTime createdAt = LocalDateTime.now();

    // @Column(name = "updated_at", nullable = false)
    // @Builder.Default
    // private LocalDateTime updatedAt = LocalDateTime.now();

    // @PreUpdate
    // public void preUpdate() {
    //     this.updatedAt = LocalDateTime.now();
    // }

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }
}