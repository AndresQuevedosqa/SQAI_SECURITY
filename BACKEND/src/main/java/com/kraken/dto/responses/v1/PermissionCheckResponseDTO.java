package com.kraken.dto.responses.v1;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
/**
 * DTO de respuesta que representa el resultado de una verificación de permisos dentro del sistema.
 * Este DTO se utiliza en operaciones de consulta y validación de seguridad, devolviendo información clara sobre los permisos disponibles y si están
 * concedidos o no al contexto evaluado.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PermissionCheckResponseDTO {
    private String permission;
    private String description;
    private String module;
    private boolean hasPermission;
}