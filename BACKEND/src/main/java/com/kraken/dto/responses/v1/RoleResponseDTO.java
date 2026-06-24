/**
 * DTO de respuesta que representa la información detallada de un rol dentro del sistema.
 * Utiliza en operaciones de consulta para devolver información detallada sobre los roles registrados en el sistema, incluyendo sus permisos asociados,
 * descripción y trazabilidad temporal.
 */

package com.kraken.dto.responses.v1;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleResponseDTO {
        public static RoleResponseDTOBuilder builder() {
            return new RoleResponseDTOBuilder();
        }
    private String id;
    private String name;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer permissionCount;
    private List<PermissionResponseDTO> permissions; // ✅ Debe ser List<PermissionResponseDTO>
}