package com.performance.scriptsPerformance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Entidad que representa el resultado detallado de un paso en una ejecución.
 * Contiene información específica de la respuesta y validaciones.
 */
@Entity
@Table(name = "performance_execution_result")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PerformanceExecutionResult {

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

    @Column(name = "step_id", length = 36, nullable = false)
    private String stepId;

    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    @Column(name = "request_method", nullable = false)
    private String requestMethod;

    @Column(name = "request_url", columnDefinition = "TEXT", nullable = false)
    private String requestUrl;

    @Column(name = "response_status_code")
    private Integer responseStatusCode;

    // Compatibilidad con esquemas legacy.
    @Column(name = "status_code")
    private Integer statusCode;

    @Column(name = "response_time_ms")
    private Long responseTimeMs;

    @Column(name = "response_headers_json", columnDefinition = "JSON")
    private String responseHeadersJson;

    @Column(name = "response_body", columnDefinition = "LONGTEXT")
    private String responseBody;

    @Column(name = "assertion_results_json", columnDefinition = "JSON")
    private String assertionResultsJson;

    @Column(name = "is_success")
    private Boolean isSuccess;

    // Compatibilidad con esquemas legacy.
    @Column(name = "success")
    private Boolean success;

    // Compatibilidad con esquemas legacy.
    @Column(name = "http_method")
    private String httpMethod;

    // Compatibilidad con esquemas legacy.
    @Column(name = "request_index")
    private Integer requestIndex;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "resolved_variables_json", columnDefinition = "JSON")
    private String resolvedVariablesJson;

    @Column(name = "resolved_extractors_json", columnDefinition = "JSON")
    private String resolvedExtractorsJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    @PreUpdate
    private void syncLegacyColumns() {
        if (responseStatusCode == null && statusCode != null) {
            responseStatusCode = statusCode;
        }
        if (statusCode == null && responseStatusCode != null) {
            statusCode = responseStatusCode;
        }

        if (isSuccess == null && success != null) {
            isSuccess = success;
        }
        if (success == null && isSuccess != null) {
            success = isSuccess;
        }

        if ((requestMethod == null || requestMethod.isBlank()) && httpMethod != null && !httpMethod.isBlank()) {
            requestMethod = httpMethod;
        }
        if ((httpMethod == null || httpMethod.isBlank()) && requestMethod != null && !requestMethod.isBlank()) {
            httpMethod = requestMethod;
        }

        if (stepOrder == null && requestIndex != null) {
            stepOrder = requestIndex;
        }
        if (requestIndex == null && stepOrder != null) {
            requestIndex = stepOrder;
        }
    }
}
