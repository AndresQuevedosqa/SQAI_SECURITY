/**
 * DTO de solicitud para asociar un usuario con una organización dentro del sistema.
 * Este DTO se utiliza en operaciones de administración de usuarios y organizaciones, permitiendo definir la relación entre un usuario y una organización, así como marcar
 * cuál de ellas será la predeterminada en su contexto de trabajo.
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UserOrganizationRequestDTO {
    @NotNull(message = "Organization ID is required")
    private String organizationId;
    
    private Boolean isDefault;
}