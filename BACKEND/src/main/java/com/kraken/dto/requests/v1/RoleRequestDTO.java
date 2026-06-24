package com.kraken.dto.requests.v1;

import lombok.Data;
import lombok.Builder;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Set;

@Data
@Builder
public class RoleRequestDTO {
    
    @NotBlank(message = "Role name is required")
    @Size(max = 50, message = "Role name cannot exceed 50 characters")
    private String name;
    
    @Size(max = 255, message = "Description cannot exceed 255 characters")
    private String description;
    
    // Códigos de permisos (para uso con enum)
    private Set<String> permissions;
    
    // IDs de permisos (para uso con base de datos)
    private Set<String> permissionIds;
    
    /**
     * Getter que prioriza permissionIds si existe, sino devuelve permissions
     */
    public Set<String> getPermissionIds() {
        return permissionIds != null ? permissionIds : permissions;
    }
}