package com.kraken.dto.responses.v1;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
/**
 * DTO de respuesta que representa los permisos y roles asociados a un usuario dentro del sistema.
 * Tiene operaciones de consulta para devolver información completa sobre los permisos y roles de un usuario, incluyendo su distribución por módulos
 * y si posee privilegios administrativos.
 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserPermissionsResponseDTO {
    private String userId;
    private String username;
    private List<String> roles;
    private List<String> permissions;
    private Map<String, List<String>> permissionsByModule;
    private boolean isAdmin;
}