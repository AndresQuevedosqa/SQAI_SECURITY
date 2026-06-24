package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import com.performance.scriptsPerformance.enums.ProxyProtocol;

import java.time.LocalDateTime;

/**
 * Entidad que representa la configuración de proxy de un script.
 * Relación 1:1 con PerformanceScript.
 */
@Entity
@Table(name = "performance_script_proxy")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceScriptProxy {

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

    @Column(name = "proxy_host", nullable = false)
    private String proxyHost;

    @Column(name = "proxy_port", nullable = false)
    private Integer proxyPort;

    @Enumerated(EnumType.STRING)
    @Column(name = "protocol", nullable = false)
    private ProxyProtocol protocol;

    @Column(name = "username")
    private String username;

    @Column(name = "password_encrypted", columnDefinition = "LONGTEXT")
    private String passwordEncrypted;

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
