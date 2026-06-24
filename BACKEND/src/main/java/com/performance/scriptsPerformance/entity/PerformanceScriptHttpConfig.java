package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Entidad que representa la configuración HTTP de un script.
 * Relación 1:1 con PerformanceScript.
 */
@Entity
@Table(name = "performance_script_http_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceScriptHttpConfig {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "script_id", length = 36, nullable = false, unique = true)
    private String scriptId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "script_id", referencedColumnName = "id", insertable = false, updatable = false)
    private PerformanceScript script;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "timeout_ms")
    private Integer timeoutMs;

    @Column(name = "follow_redirects")
    private Boolean followRedirects;

    @Column(name = "ssl_verify")
    private Boolean sslVerify;

    @Column(name = "keep_alive")
    private Boolean keepAlive;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "updated_by")
    private String updatedBy;
}
