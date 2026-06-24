package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Entidad que registra el histórico de auditoría de cambios en organizaciones.
 * Almacena información sobre creación, actualización y eliminación de organizaciones.
 */
@Entity
@Table(name = "organization_audit_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganizationAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false, length = 100)
    private String organizationId;

    @Column(name = "action", nullable = false, length = 50)
    private String action; // CREATE, UPDATE, DELETE

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy; // Usuario que realizó la acción

    @Column(name = "details", columnDefinition = "JSON")
    private String details; // JSON con detalles del cambio

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
