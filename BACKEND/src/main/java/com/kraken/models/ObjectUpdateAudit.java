package com.kraken.models;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.UUID;
@Entity
@Table(name = "object_update_audit")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ObjectUpdateAudit {
    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;
    @Column(nullable = false)
    private String userId; // Usuario que realizó la modificación
    @Column(nullable = false)
    private String organizationId; // Organización
    @Column(nullable = false)
    private String applicationId; // Aplicación
    @Column(nullable = false)
    private String objectName; // Nombre del objeto actualizado
    @Column(nullable = false)
    private String oldValue; // Valor anterior
    @Column(nullable = false)
    private String newValue; // Valor nuevo
    @Column(nullable = false)
    private LocalDateTime updatedAt; // Fecha y hora de la actualización
    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
    }
}