package com.kraken.models;

import jakarta.persistence.Entity;
import jakarta.persistence.*;
import lombok.*;
import net.bytebuddy.asm.Advice;
import org.checkerframework.checker.units.qual.C;

import java.time.LocalDateTime;

@Entity
@Table(name = "test_case_discard_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TestCaseDiscardHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "test_automation_id", length = 36, nullable = false)
    private String testAutomationId;

    @Column(name = "discarded_by", nullable = false)
    private String discardedBy;

    @Builder.Default
    @Column(name = "discarded_at", nullable = false, updatable = false)
    private LocalDateTime discardedAt = LocalDateTime.now();

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "organization_id", nullable = false, length = 36)
    private String organizationId;

    @Builder.Default
    @Column(name = "status", nullable = false)
    private String status = "DISCARDED";

    // Campos para la aprobación de líder.
    @Column(name = "case_type", nullable = false)
    private String caseType; // Aquí tiene casos: Estándar, Recomendado

    @Column(name = "leader_action")
    private String leaderAction; // Podría tener aprobado y desaprobado.

    @Column(name = "leader_comments", length = 2000)
    private String leaderComments;

    @Column(name = "reviewed_by")
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "expiration_date")
    private LocalDateTime expirationDate;
}
