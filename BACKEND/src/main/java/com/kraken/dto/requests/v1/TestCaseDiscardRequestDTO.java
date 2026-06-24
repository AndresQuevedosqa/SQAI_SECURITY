package com.kraken.dto.requests.v1;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTO de solicitud para registrar el descarte de un caso de prueba.
 * Este DTO se utiliza para crear un nuevo registro de historial de descarte,
 * incluyendo información sobre quién lo descartó, razones y estado.
 * 
 * Nota: El campo 'discardedBy' se obtiene automáticamente del usuario autenticado,
 * por lo que no es necesario enviarlo en el payload.
 */
@Data
public class TestCaseDiscardRequestDTO {
    
    @NotNull(message = "Test automation ID is required")
    @JsonProperty("test_automation_id")
    private String testAutomationId;
    
    @JsonProperty("discarded_at")
    private LocalDateTime discardedAt;
    
    private String reason;
    
    @NotBlank(message = "Organization ID is required")
    @JsonProperty("organization_id")
    private String organizationId;
    
    @NotBlank(message = "Status is required")
    private String status;
    
    @NotBlank(message = "Case type is required")
    @JsonProperty("case_type")
    private String caseType;

    // Compatibilidad legacy: permite que servicios accedan por testCaseId (Long/String)
    @JsonIgnore
    public String getTestCaseId() {
        return testAutomationId;
    }

    @JsonIgnore
    public void setTestCaseId(String id) {
        this.testAutomationId = id;
    }

    // Para compatibilidad con código que usa Long
    @JsonIgnore
    public void setTestCaseId(Long id) {
        this.testAutomationId = id != null ? id.toString() : null;
    }
    
    @JsonProperty("created_by")
    private String createdBy;
}
