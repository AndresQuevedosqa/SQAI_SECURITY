package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.responses.v1.*;
import com.kraken.enums.Permission;
import com.kraken.enums.SystemRole;
import com.kraken.models.PermissionAudit;
import com.kraken.models.Role;
import com.kraken.repositories.PermissionAuditRepository;
import com.kraken.services.v1.AclService;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/acl")
@RequiredArgsConstructor
@Slf4j
public class AclController {

    private final AclService aclService;
    private final SecurityUtils securityUtils;
    private final PermissionAuditRepository permissionAuditRepository;

    /**
     * Obtener permisos del usuario actual - ENDPOINT PRINCIPAL PARA REACT
     */
    @GetMapping("/me")
    public ResponseEntity<UserPermissionsResponseDTO> getCurrentUserPermissions() {
        try {
            var currentUser = securityUtils.getCurrentAuthenticatedUser();
            Set<Permission> userPermissions = aclService.getUserPermissions(currentUser);

            // Obtener roles del usuario (asumiendo relación User -> Role)
            List<String> roleNames = new ArrayList<>();
            if (currentUser.getRoles() != null) {
                roleNames = currentUser.getRoles().stream()
                        .map(Role::getName)
                        .collect(Collectors.toList());
            }

            List<String> permissionCodes = userPermissions.stream()
                    .map(Permission::name)
                    .collect(Collectors.toList());

            // Agrupar por módulo usando el método del enum
            Map<String, List<String>> permissionsByModule = userPermissions.stream()
                    .collect(Collectors.groupingBy(
                            Permission::getModule,
                            Collectors.mapping(Permission::name, Collectors.toList())));

            boolean isAdmin = roleNames.contains("ADMINISTRATOR") || roleNames.contains("ADMIN");

            UserPermissionsResponseDTO response = UserPermissionsResponseDTO.builder()
                    .userId(currentUser.getId())
                    .username(currentUser.getUsername())
                    .roles(roleNames)
                    .permissions(permissionCodes)
                    .permissionsByModule(permissionsByModule)
                    .isAdmin(isAdmin)
                    .build();

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting current user permissions", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Verificar múltiples permisos - ÚTIL PARA COMPONENTES REACT
     */
    @PostMapping("/check-permissions")
    public ResponseEntity<Map<String, Boolean>> checkMultiplePermissions(@RequestBody List<String> permissionNames) {
        Map<String, Boolean> results = new HashMap<>();

        for (String permissionName : permissionNames) {
            try {
                Permission permission = Permission.valueOf(permissionName);
                boolean hasPermission = aclService.hasPermission(permission);
                results.put(permissionName, hasPermission);
            } catch (IllegalArgumentException e) {
                results.put(permissionName, false);
            }
        }

        return ResponseEntity.ok(results);
    }

    /**
     * Verificar un permiso específico
     */
    @GetMapping("/check/{permission}")
    public ResponseEntity<PermissionCheckResponseDTO> checkPermission(@PathVariable String permission) {
        try {
            Permission perm = Permission.valueOf(permission);
            boolean hasPermission = aclService.hasPermission(perm);

            PermissionCheckResponseDTO response = PermissionCheckResponseDTO.builder()
                    .permission(permission)
                    .description(perm.getDescription())
                    .module(perm.getModule())
                    .hasPermission(hasPermission)
                    .build();

            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Obtener todos los permisos disponibles del sistema
     */
    @GetMapping("/permissions")
    public ResponseEntity<List<PermissionResponseDTO>> getAllAvailablePermissions() {
        List<PermissionResponseDTO> permissions = Arrays.stream(Permission.values())
                .map(permission -> {
                    String permissionName = permission.name();
                    
                    return PermissionResponseDTO.builder()
                            .id(permissionName)
                            .code(permissionName)
                            .name(permission.getDescription())
                            .description(permission.getDescription())
                            .module(permission.getModule())
                            .isReadOnly(isReadOnlyPermission(permissionName))
                            .isWritePermission(isWritePermission(permissionName))
                            .isProfilePermission("PROFILE".equals(permission.getModule()))
                            .isDashboardPermission("DASHBOARD".equals(permission.getModule()))
                            .createdAt(LocalDateTime.now())
                            .build();
                })
                .collect(Collectors.toList());

        return ResponseEntity.ok(permissions);
    }

    /**
     * Obtener permisos agrupados por módulo
     */
    @GetMapping("/permissions/by-module")
    public ResponseEntity<Map<String, List<String>>> getPermissionsByModule() {
        Map<String, List<String>> permissionsByModule = Arrays.stream(Permission.values())
                .collect(Collectors.groupingBy(
                        Permission::getModule,
                        Collectors.mapping(Permission::name, Collectors.toList())));

        return ResponseEntity.ok(permissionsByModule);
    }

    /**
     * Obtener roles del sistema - ACTUALIZADO SEGÚN MATRIZ
     */
    // @GetMapping("/roles")
    // @RequirePermission(Permission.ROLES_INDEX)
    // public ResponseEntity<List<RoleResponseDTO>> getAllSystemRoles() {
    //     List<RoleResponseDTO> roles = Arrays.stream(SystemRole.values())
    //             .map(role -> {
    //                 Set<String> permissionNames = role.getPermissions().stream()
    //                         .map(Permission::name)
    //                         .collect(Collectors.toSet());

    //                 return RoleResponseDTO.builder()
    //                         .id(role.name())
    //                         .name(role.name())
    //                         .description(getDisplayNameForRole(role)) // Usar método auxiliar
    //                         .permissionCount(role.getPermissions().size())
    //                         .createdAt(LocalDateTime.now())
    //                         .permissions(permissionNames)
    //                         .build();
    //             })
    //             .collect(Collectors.toList());

    //     return ResponseEntity.ok(roles);
    // }

    /**
     * Obtener permisos de un rol específico - ACTUALIZADO SEGÚN MATRIZ
     */
    @GetMapping("/roles/{roleName}")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<RoleResponseDTO> getRolePermissions(@PathVariable String roleName) {
        try {
            SystemRole role = SystemRole.valueOf(roleName.toUpperCase());

            // ✅ CORREGIR: Crear List<PermissionResponseDTO> en lugar de Set<String>
            List<PermissionResponseDTO> permissions = role.getPermissions().stream()
                    .map(permission -> PermissionResponseDTO.builder()
                            .id(permission.name())
                            .code(permission.name())
                            .name(permission.getDescription())
                            .description(permission.getDescription())
                            .module(permission.getModule())
                            .isReadOnly(isReadOnlyPermission(permission.name()))
                            .isWritePermission(isWritePermission(permission.name()))
                            .build())
                    .collect(Collectors.toList());

            RoleResponseDTO response = RoleResponseDTO.builder()
                    .id(role.name())
                    .name(role.name())
                    .description(getDisplayNameForRole(role))
                    .permissionCount(role.getPermissions().size()) // ✅ DESCOMENTAR esta línea
                    .createdAt(LocalDateTime.now())
                    .permissions(permissions) // ✅ Ahora es List<PermissionResponseDTO>
                    .build();

            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Auditoría de permisos - ACTUALIZADO SEGÚN MATRIZ
     */
    @GetMapping("/audit")
    @RequirePermission(Permission.LOGS_INDEX)
    public ResponseEntity<Page<PermissionAudit>> getPermissionAudit(Pageable pageable) {
        Page<PermissionAudit> auditLog = permissionAuditRepository.findAll(pageable);
        return ResponseEntity.ok(auditLog);
    }

    /**
     * Información del sistema ACL
     */
    @GetMapping("/info")
    public ResponseEntity<AclSystemInfoResponseDTO> getSystemInfo() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("activeUsers", 0); // Implementar según necesidad
        stats.put("totalModules", getAvailableModules().size());

        AclSystemInfoResponseDTO info = AclSystemInfoResponseDTO.builder()
                .version("1.0.0")
                .system("Kraken ACL System")
                .totalPermissions(Permission.values().length)
                .totalRoles(SystemRole.values().length)
                .availableModules(getAvailableModules())
                .stats(stats)
                .build();

        return ResponseEntity.ok(info);
    }

    /**
     * Health check del sistema ACL
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> health = new HashMap<>();

        try {
            health.put("status", "UP");
            health.put("timestamp", LocalDateTime.now());
            health.put("permissions", Permission.values().length);
            health.put("roles", SystemRole.values().length);
            health.put("auditRecords", permissionAuditRepository.count());

            return ResponseEntity.ok(health);
        } catch (Exception e) {
            health.put("status", "DOWN");
            health.put("error", e.getMessage());
            return ResponseEntity.status(503).body(health);
        }
    }

    /**
     * Obtener estadísticas de permisos por rol - CORREGIDO
     */
    @GetMapping("/stats/permissions-by-role")
    @RequirePermission(Permission.LOGS_INDEX)
    public ResponseEntity<Map<String, Object>> getPermissionStatsByRole() {
        Map<String, Object> stats = new HashMap<>();

        for (SystemRole role : SystemRole.values()) {
            Map<String, Object> roleStats = new HashMap<>();
            roleStats.put("totalPermissions", role.getPermissions().size()); // CORREGIDO: usar .size()
            roleStats.put("permissionsByModule", role.getPermissions().stream()
                    .collect(Collectors.groupingBy(
                            Permission::getModule,
                            Collectors.counting())));
            
            // CORREGIDO: usar métodos auxiliares en lugar de métodos que no existen
            long readOnlyCount = role.getPermissions().stream()
                    .mapToLong(p -> isReadOnlyPermission(p.name()) ? 1 : 0)
                    .sum();
            long writeCount = role.getPermissions().stream()
                    .mapToLong(p -> isWritePermission(p.name()) ? 1 : 0)
                    .sum();
            
            roleStats.put("readOnlyPermissions", readOnlyCount);
            roleStats.put("writePermissions", writeCount);

            stats.put(role.name(), roleStats);
        }

        return ResponseEntity.ok(stats);
    }

    // ==================== MÉTODOS AUXILIARES ====================

    /**
     * Obtiene el nombre de visualización para un rol
     */
    private String getDisplayNameForRole(SystemRole role) {
        switch (role) {
            case ADMINISTRATOR:
                return "Administrator";
            case TEST_LEADER:
                return "Test Leader";
            case TEST_ANALYST:
                return "Test Analyst";
            default:
                return role.name().replace("_", " ");
        }
    }

    /**
     * Determina si un permiso es de solo lectura
     */
    private boolean isReadOnlyPermission(String permissionName) {
        return permissionName.contains("INDEX") || 
               permissionName.contains("VIEW") || 
               permissionName.contains("AUDIT");
    }

    /**
     * Determina si un permiso es de escritura
     */
    private boolean isWritePermission(String permissionName) {
        return permissionName.contains("CREATE") || 
               permissionName.contains("EDIT") || 
               permissionName.contains("DELETE") || 
               permissionName.contains("UPDATE") ||
               permissionName.contains("EXECUTE") ||
               permissionName.contains("PROCESS") ||
               permissionName.contains("APPROVE");
    }

    /**
     * Obtiene los módulos disponibles del sistema
     */
    private List<String> getAvailableModules() {
        return Arrays.stream(Permission.values())
                .map(Permission::getModule)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }
}