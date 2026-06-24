package com.kraken.dto.responses.v1;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * DTO de respuesta que proporciona información general del sistema ACL (Access Control List).
 * Se utiliza en operaciones de consulta para obtener información consolidada sobre el estado y configuración del sistema ACL, incluyendo métricas de permisos,
 * roles, módulos disponibles y estadísticas generales.
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AclSystemInfoResponseDTO {
    private String version;
    private String system;
    private Integer totalPermissions;
    private Integer totalRoles;
    private List<String> availableModules;
    private Map<String, Object> stats;
}