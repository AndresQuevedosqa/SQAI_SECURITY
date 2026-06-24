package com.kraken.dto.responses.v1;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
/**
 * DTO de respuesta que representa la información de una organización dentro del sistema.
 * Se utiliza en operaciones de consulta para devolver información detallada sobre las organizaciones registradas en el sistema, incluyendo su identificador,
 * nombre, descripción y trazabilidad temporal.
 */
@Data
@Builder
public class OrganizationResponseDTO {
    private String id;
    private String name;
    private String slug;
    private LocalDateTime createdAt;
    private String description;
    private LocalDateTime updatedAt;
    private Integer active;
}