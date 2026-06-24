package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;
/**
 * Entidad que representa un caso de prueba dentro del sistema.
 * Esta entidad permite gestionar los casos de prueba de manera estructurada, asegurando trazabilidad temporal, control de aprobación y sincronización,
 * además de mantener relaciones con sectores de negocio, servicios y aplicaciones.
 */

@Entity
@Table(name = "test_case")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Access(AccessType.FIELD) // Force Hibernate to use field access
public class TestCase {

    @Id
    @Column(name = "random_id", length = 100)
    private String randomId;

    @Column(name = "test_automation_id", length = 100)
    private String testAutomationId;

    /**
     * Sincroniza ambos identificadores para compatibilidad dual.
     */
    public void syncIds() {
        if (randomId != null && testAutomationId == null) {
            testAutomationId = randomId;
        } else if (testAutomationId != null && randomId == null) {
            randomId = testAutomationId;
        }
    }

    @Column(name = "attributes", columnDefinition = "JSON")
    private String attributes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_type_id")
    private TestType testType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_standard_transversal_id")
    private TestStandardTransversal testStandardTransversal;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_sector_id")
    private BusinessSector businessSector;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private ServiceCatalog service;

    @Column(name = "is_approved", nullable = false)
    @Builder.Default
    private boolean isApproved = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private User approvedBy;

    @Column(name = "is_synced", nullable = false)
    @Builder.Default
    private boolean isSynced = false;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "library_application_id", nullable = false)
    private LibraryApplication libraryApplication;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    // @Column(name = "execution_id", nullable = false)
    // private String executionId;
    // Removed misplaced @Table annotation
    // ===== FEAT-06: Exportación a Jira/Azure DevOps (Sprint 1, B-01) =====
    
    @Column(name = "steps", columnDefinition = "JSON NOT NULL DEFAULT '[]'", nullable = false)
    @Builder.Default
    private String steps = "[]"; // Array de {action, expected_result} — utilizado por JiraAdapter y AzureAdapter
    
    @Column(name = "is_ready", nullable = false)
    @Builder.Default
    private boolean isReady = false; // Precondición: caso debe estar listo para exportar
    

    @Column(name = "is_locked", nullable = false)
    private boolean locked = false; // Postcondición: caso bloqueado post-exportación exitosa

    // Explicit getter/setter to avoid Lombok generating isLocked()
    public boolean getLocked() {
        return locked;
    }
    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    /**
     * Estado de validación del caso de prueba (ej: PENDING, VALID, INVALID, etc.)
     */
    private String validationStatus;

    @Column(name = "locked_at")
    private LocalDateTime lockedAt; // Fecha de bloqueo en exportación exitosa

    @Column(name = "unlocked_by", length = 36)
    private String unlockedBy; // Usuario admin que ejecuta unlock

    @Column(name = "unlock_reason", columnDefinition = "TEXT")
    private String unlockReason; // Motivo obligatorio de desbloqueo

    @Column(name = "unlock_date")
    private LocalDateTime unlockDate; // Fecha de desbloqueo
    
    @Column(name = "module_type", columnDefinition = "ENUM('TEST_GENERATOR','KRAKEN') NOT NULL DEFAULT 'TEST_GENERATOR'", nullable = false)
    @Builder.Default
    private String moduleType = "TEST_GENERATOR"; // TEST_GENERATOR (exportable) vs KRAKEN (no exportable)
    
    @Column(name = "latest_export_id")
    private String latestExportId; // UUID desnormalizado: vincula al test_case_exports más reciente

    // ===== End FEAT-06 =====

    // ===== FEAT-14: UUID público para el patrón D-T-J (API expone UUID, backend usa PK interna) =====
    @Column(name = "public_id", length = 36, unique = true, nullable = false, updatable = false)
    private String publicId;

    @PrePersist
    private void generatePublicId() {
        if (publicId == null) {
            publicId = UUID.randomUUID().toString();
        }
    }

    // ===== FEAT-10 B-33: trazabilidad de origen desde RiskAnalysis =====
    @Column(name = "source_analysis_id")
    private Long sourceAnalysisId;

    // @ManyToOne(fetch = FetchType.LAZY)
    // @JoinColumn(name = "organization_id", nullable = false)
    // private Organization organization;

}

