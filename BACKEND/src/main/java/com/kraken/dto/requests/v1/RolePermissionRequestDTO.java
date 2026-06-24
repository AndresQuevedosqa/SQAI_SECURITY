package com.kraken.dto.requests.v1;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * DTO de solicitud para la gestión de permisos asociados a un rol dentro del sistema.
 * Se utiliza en operaciones de administración de roles y permisos para definir claramente la acción a ejecutar sobre los permisos de un rol.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RolePermissionRequestDTO {
    
    @NotBlank(message = "Role ID is required")
    private String roleId;
    
    @NotNull(message = "Permission IDs list is required")
    private List<String> permissionIds;
    
    private String action; // "ADD", "REMOVE", "REPLACE"
}