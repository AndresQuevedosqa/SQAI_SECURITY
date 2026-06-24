package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.responses.v1.OrganizationAuditLogResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.models.OrganizationAuditLog;
import com.kraken.services.v1.OrganizationAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controlador para acceder al histórico de auditoría de organizaciones.
 * Proporciona endpoints para consultar registros de auditoría de creación, actualización y eliminación de organizaciones.
 */
@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/audit-log")
@RequiredArgsConstructor
public class OrganizationAuditLogController {

    private final OrganizationAuditLogService auditLogService;

    /**
     * Obtiene el histórico de auditoría para una organización específica.
     * GET /api/v1/organizations/{organizationId}/audit-log?page=0&size=20
     * 
     * @param organizationId ID de la organización
     * @param pageable Información de paginación
     * @return Página con registros de auditoría ordenados por fecha descendente
     */
    @GetMapping
    @RequirePermission(Permission.ORGANIZATION_LOG)
    public ResponseEntity<Page<OrganizationAuditLogResponseDTO>> getAuditHistory(
            @PathVariable String organizationId,
            Pageable pageable
    ) {
        Page<OrganizationAuditLog> auditLogs = auditLogService.getAuditHistory(organizationId, pageable);
        Page<OrganizationAuditLogResponseDTO> response = auditLogs.map(this::mapToDTO);
        return ResponseEntity.ok(response);
    }

    /**
     * Obtiene el histórico de auditoría filtrado por acción y fecha.
     * GET /api/v1/organizations/{organizationId}/audit-log/filtered?action=CREATE&from=2025-01-01&to=2025-12-31&page=0&size=20
     * 
     * @param organizationId ID de la organización
     * @param action Tipo de acción (CREATE, UPDATE, DELETE) - opcional
     * @param fromDate Fecha de inicio - opcional
     * @param toDate Fecha de fin - opcional
     * @param pageable Información de paginación
     * @return Página con registros de auditoría filtrados
     */
    @GetMapping("/filtered")
    @RequirePermission(Permission.ORGANIZATION_LOG)
    public ResponseEntity<Page<OrganizationAuditLogResponseDTO>> getAuditHistoryFiltered(
            @PathVariable String organizationId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            Pageable pageable
    ) {
        // Parse dates if provided
        java.time.LocalDateTime from = fromDate != null ? java.time.LocalDateTime.parse(fromDate) : null;
        java.time.LocalDateTime to = toDate != null ? java.time.LocalDateTime.parse(toDate) : null;
        
        Page<OrganizationAuditLog> auditLogs = auditLogService.getAuditHistoryFiltered(organizationId, action, from, to, pageable);
        Page<OrganizationAuditLogResponseDTO> response = auditLogs.map(this::mapToDTO);
        return ResponseEntity.ok(response);
    }

    /**
     * Obtiene el último registro de auditoría para una organización.
     * GET /api/v1/organizations/{organizationId}/audit-log/last
     * 
     * @param organizationId ID de la organización
     * @return Último registro de auditoría o null si no existe
     */
    @GetMapping("/last")
    @RequirePermission(Permission.ORGANIZATION_LOG)
    public ResponseEntity<OrganizationAuditLogResponseDTO> getLastAuditEntry(
            @PathVariable String organizationId
    ) {
        OrganizationAuditLog lastEntry = auditLogService.getLastAuditEntry(organizationId);
        if (lastEntry == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(mapToDTO(lastEntry));
    }

    private OrganizationAuditLogResponseDTO mapToDTO(OrganizationAuditLog auditLog) {
        return new OrganizationAuditLogResponseDTO(
                auditLog.getId(),
                auditLog.getOrganizationId(),
                auditLog.getAction(),
                auditLog.getCreatedBy(),
                auditLog.getDetails(),
                auditLog.getCreatedAt()
        );
    }
}
