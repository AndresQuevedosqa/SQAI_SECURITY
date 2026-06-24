package com.kraken.dto.requests.v1;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * DTO de solicitud para sincronizar los permisos asociados a un rol dentro del sistema.
 * Se da en peraciones de administración de roles y permisos, permitiendo reemplazar o actualizar de manera consistente los permisos asociados a un rol,
 * y proporcionando trazabilidad mediante un campo opcional de auditoría.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SyncRolePermissionsRequestDTO {
    
    @NotBlank(message = "Role ID is required")
    private String roleId;
    
    @NotNull(message = "Permission IDs list is required")
    private List<String> permissionIds;
    
    // Campo opcional para auditoría
    private String reason;
}