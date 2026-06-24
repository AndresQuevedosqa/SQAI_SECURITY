package com.kraken.dto.responses.v1;

import lombok.Builder;
import lombok.Data;
import java.time.LocalDateTime;
/**
 * DTO de respuesta que representa la información detallada de un permiso dentro del sistema.
 * Se utiliza en operaciones de consulta para devolver información detallada sobre los permisos configurados en el sistema, incluyendo sus características,
 * módulo de pertenencia y trazabilidad temporal.
 */

@Data
@Builder
public class PermissionResponseDTO {
        public static PermissionResponseDTOBuilder builder() {
            return new PermissionResponseDTOBuilder();
        }
    private String id;
    private String code;
    private String name;
    private String description;
    private String module;
    
    @Builder.Default
    private boolean isReadOnly = false;
    
    @Builder.Default
    private boolean isWritePermission = true;
    
    @Builder.Default
    private boolean isProfilePermission = false;
    
    @Builder.Default
    private boolean isDashboardPermission = false;
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}