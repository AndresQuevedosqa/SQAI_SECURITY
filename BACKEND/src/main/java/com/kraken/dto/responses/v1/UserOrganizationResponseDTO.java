package com.kraken.dto.responses.v1;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
/**
 * DTO de respuesta que representa la relación entre un usuario y una organización dentro del sistema.
 * Utiliza operaciones de consulta para devolver información sobre las organizaciones a las que pertenece un usuario, incluyendo cuál es su organización
 * principal o predeterminada y la trazabilidad temporal de la relación.
 */

@Data
@Builder
public class UserOrganizationResponseDTO {
    private String id;
    private String userId;
    private String organizationId;
    private String organizationName;
    private String organizationSlug;
    private Boolean isDefault;
    private LocalDateTime createdAt;
}