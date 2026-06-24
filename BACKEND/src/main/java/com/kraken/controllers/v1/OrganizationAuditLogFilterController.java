package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.responses.v1.OrganizationAuditLogCreatedByFilterResponseDTO;
import com.kraken.dto.responses.v1.OrganizationAuditLogCreatedByFilterResponseDTO.CreatedByOptionDTO;
import com.kraken.enums.Permission;
import com.kraken.models.User;
import com.kraken.services.v1.OrganizationAuditLogService;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.springframework.http.HttpStatus.FORBIDDEN;

@RestController
@RequestMapping("/api/v1/organizations/audit-log")
@RequiredArgsConstructor
public class OrganizationAuditLogFilterController {

    private final OrganizationAuditLogService auditLogService;
    private final SecurityUtils securityUtils;

    /**
     * Devuelve opciones del filtro created_by usando la organización de la sesión activa.
     * GET /api/v1/organizations/audit-log/created-by?created_by={idONombreOpcional}
     */
    @GetMapping("/created-by")
    @RequirePermission(Permission.ORGANIZATION_LOG)
    public ResponseEntity<OrganizationAuditLogCreatedByFilterResponseDTO> getCreatedByFilter(
            @RequestParam(name = "created_by", required = false) String createdBy
    ) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        if (currentUser.getDefaultOrganization() == null || currentUser.getDefaultOrganization().getId() == null) {
            throw new ResponseStatusException(FORBIDDEN, "Acceso denegado");
        }

        String organizationId = currentUser.getDefaultOrganization().getId();
        List<CreatedByOptionDTO> createdByOptions = auditLogService.getCreatedByFilterValues(organizationId, createdBy);
        return ResponseEntity.ok(new OrganizationAuditLogCreatedByFilterResponseDTO(createdByOptions));
    }
}
