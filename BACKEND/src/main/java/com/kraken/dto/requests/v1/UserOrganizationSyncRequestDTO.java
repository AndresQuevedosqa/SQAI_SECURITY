/**
 * DTO de solicitud para sincronizar las organizaciones asociadas a un usuario dentro del sistema.
 * Se utiliza en operaciones de administración de usuarios y organizaciones, permite reemplazar o actualizar de manera consistente las organizaciones asociadas a un usuario,
 * y proporcionando la opción de definir cuál será la organización predeterminada.
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class UserOrganizationSyncRequestDTO {
    @NotNull(message = "User ID is required")
    private String userId;
    
    @Size(min = 1, message = "At least one organization is required")
    private List<@NotNull String> organizationIds;
    
    private String defaultOrganizationId;
}