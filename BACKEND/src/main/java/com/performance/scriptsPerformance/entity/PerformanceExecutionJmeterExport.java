package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Entidad que realiza seguimiento de las exportaciones a JMeter.
 * Almacena información sobre archivos JMX generados y sus ubicaciones.
 */
@Entity
@Table(name = "performance_execution_jmeter_export")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceExecutionJmeterExport {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "execution_id", length = 36, nullable = false)
    private String executionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "execution_id", referencedColumnName = "id", insertable = false, updatable = false)
    private PerformanceExecution execution;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "jmx_content", columnDefinition = "LONGTEXT", nullable = false)
    private String jmxContent;

    @Column(name = "jmx_file_path")
    private String jmxFilePath;

    @Column(name = "export_format")
    private String exportFormat;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "exported_at")
    private LocalDateTime exportedAt;
}
