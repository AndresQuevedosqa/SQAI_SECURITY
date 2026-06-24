package com.kraken.models;

import lombok.*;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;
import java.util.UUID;
/**
 * Entidad que registra auditorías de permisos dentro del sistema.
 * Esta entidad permite mantener un registro detallado de las acciones de permisos,
 * facilitando el monitoreo de accesos, la detección de intentos fallidos y el cumplimiento de políticas de seguridad dentro del sistema.
 */

@Entity
@Table(name = "permission_audit")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PermissionAudit {
    
    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "permission_name", nullable = false, length = 100)
    private String permissionName;

    @Column(name = "resource_id", length = 100)
    private String resourceId;

    @Column(name = "action", length = 50)
    @Enumerated(EnumType.STRING)
    private AuditAction action;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "created_at", nullable = false, updatable = false)
    @CreationTimestamp
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }
}