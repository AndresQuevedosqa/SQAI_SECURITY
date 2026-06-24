package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
/**
 * Entidad que representa una solicitud de generación o gestión de casos de prueba dentro del sistema.
 * Esta permite gestionar las solicitudes de casos de prueba de manera estructurada, asegurando trazabilidad temporal, control de tokens y estadísticas sobre la aceptación,
 * modificación o descarte de los casos generados.
 */

@Entity
@Table(name = "test_case_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class TestCaseRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false, length = 255)
    private String requestId;

    @Column(name = "prompt", columnDefinition = "TEXT")
    private String prompt;

    @Column(name = "input_user", columnDefinition = "TEXT")
    private String inputUser;

    @Column(name = "file_text", columnDefinition = "MEDIUMTEXT")
    private String fileText;

    @Column(name = "output", columnDefinition = "MEDIUMTEXT")
    private String output;

    @Column(name = "error", columnDefinition = "TEXT")
    private String error;

    @Column(name = "model_used", nullable = false, length = 255)
    private String modelUsed;

    @Column(name = "provider", nullable = false, length = 255)
    private String provider;

    @Builder.Default
    @Column(name = "prompt_tokens", nullable = false)
    private int promptTokens = 0;

    @Builder.Default
    @Column(name = "completion_tokens", nullable = false)
    private int completionTokens = 0;

    @Builder.Default
    @Column(name = "total_tokens", nullable = false)
    private int totalTokens = 0;

    @Builder.Default
    @Column(name = "test_cases_count", nullable = false)
    private int testCasesCount = 0;

    @Builder.Default
    @Column(name = "accepted_test_cases", nullable = false)
    private int acceptedTestCases = 0;

    @Builder.Default
    @Column(name = "modified_test_cases", nullable = false)
    private int modifiedTestCases = 0;

    @Builder.Default
    @Column(name = "discarded_test_cases", nullable = false)
    private int discardedTestCases = 0;

    @Column(name = "created_by", nullable = false, length = 36)
    private String createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    @Column(name = "review_end_date")
    private LocalDateTime reviewEndDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "library_application_id", nullable = true, length = 255)
    private String libraryApplicationId;

    // ============================================================
    // F8 (2026-06) — async pattern columns. NULL para registros
    // legacy (interpretado como COMPLETED en la capa de servicio).
    // Doc: SQAi_AI/Docs/F8-1-3-DB-SCHEMA.md
    // ============================================================

    /**
     * Estado del job AI: PENDING, RUNNING, COMPLETED, FAILED, CANCELLED.
     * NULL para registros legacy (pre-F8) — la capa de servicio los
     * interpreta como COMPLETED via {@link com.kraken.enums.JobStatus#fromStringOrLegacy(String)}.
     */
    @Column(name = "status", length = 20)
    private String status;

    /** Cuándo el @Async task pasó a status RUNNING. NULL si nunca ejecutó. */
    @Column(name = "started_at")
    private LocalDateTime startedAt;

    /** Cuándo el job pasó a estado terminal (COMPLETED/FAILED/CANCELLED). */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /**
     * F8 (Q5): cuándo el user pidió cancel. Si n8n responde después,
     * el output igual se persiste para auditoría pero status sigue CANCELLED.
     */
    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    /** Duración total = completed_at - started_at en ms. Denormalizado para métricas. */
    @Column(name = "execution_time_ms")
    private Long executionTimeMs;

    // @ManyToOne(fetch = FetchType.LAZY)
    // @JoinColumn(name = "service_id")
    // private ServiceEntity service;

    // @ManyToOne(fetch = FetchType.LAZY)
    // @JoinColumn(name = "sector_id")
    // private Sector sector;

    // @ManyToOne(fetch = FetchType.LAZY)
    // @JoinColumn(name = "test_type_id")
    // private TestType testType;

    // @Column(name = "attributes", columnDefinition = "TEXT")
    // private String attributes;


}

