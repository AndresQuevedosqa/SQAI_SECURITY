package com.kraken.controllers.v1;

import com.kraken.annotations.CheckOrganizationActive;
import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.RolePermissionRequestDTO;
import com.kraken.dto.responses.v1.PermissionResponseDTO;
import com.kraken.dto.responses.v1.RoleResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.enums.SystemRole;
import com.kraken.models.PermissionAudit;
import com.kraken.models.Role;
import com.kraken.models.User;
import com.kraken.repositories.PermissionAuditRepository;
import com.kraken.repositories.PermissionRepository;
import com.kraken.repositories.RoleRepository;
import com.kraken.repositories.UserRepository;
import com.kraken.services.v1.AclService;
import com.kraken.utilities.SecurityUtils;
import com.kraken.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import com.kraken.dto.requests.v1.SyncRolePermissionsRequestDTO;
import java.util.HashSet;

@RestController
@RequestMapping("/api/v1/permissions")
@RequiredArgsConstructor
@Slf4j
public class PermissionController {

    private final AclService aclService;
    private final SecurityUtils securityUtils;
    private final PermissionAuditRepository permissionAuditRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;

    /**
     * Obtiene los permisos del usuario actual autenticado como códigos string,
     * incluyendo permisos FEAT-10 que no están en el enum Permission de Java.
     */
    @GetMapping("/current-user")
    public ResponseEntity<Set<String>> getCurrentUserPermissions() {
        var currentUser = securityUtils.getCurrentAuthenticatedUser();
        Set<String> permissionCodes = currentUser.getRoles().stream()
                .flatMap(role -> role.getPermissions().stream())
                .map(com.kraken.models.Permission::getCode)
                .collect(java.util.stream.Collectors.toSet());
        return ResponseEntity.ok(permissionCodes);
    }

    /**
     * Verifica si el usuario actual tiene un permiso específico
     */
    @GetMapping("/check/{permission}")
    public ResponseEntity<Map<String, Object>> checkPermission(@PathVariable String permission) {
        try {
            Permission perm = Permission.valueOf(permission);
            boolean hasPermission = aclService.hasPermission(perm);

            Map<String, Object> response = new HashMap<>();
            response.put("hasPermission", hasPermission);
            response.put("permission", permission);

            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("hasPermission", false);
            errorResponse.put("error", "Invalid permission: " + permission);

            return ResponseEntity.badRequest().body(errorResponse);
        }
    }

    /**
     * Verifica si el usuario actual tiene múltiples permisos específicos (GET)
     */
    @GetMapping("/check-multiple-with-flags")
    public ResponseEntity<Map<String, Object>> checkMultiplePermissionsWithFlags(
            @RequestParam List<String> permissionCodes) {
        Map<String, Object> response = new HashMap<>();
        Map<String, Boolean> permissionResults = new HashMap<>();
        List<String> invalidPermissions = new ArrayList<>();

        try {
            // Iterar sobre cada código de permiso recibido
            for (String permissionCode : permissionCodes) {
                try {
                    Permission permission = Permission.valueOf(permissionCode); // Convertir a enum
                    boolean hasPermission = aclService.hasPermission(permission); // Verificar permiso
                    permissionResults.put(permissionCode, hasPermission);
                } catch (IllegalArgumentException e) {
                    // Si el código no es válido, agregarlo a la lista de inválidos
                    permissionResults.put(permissionCode, false);
                    invalidPermissions.add(permissionCode);
                }
            }

            // Construir la respuesta
            response.put("permissions", permissionResults);
            response.put("invalidPermissions", invalidPermissions);
            response.put("success", true);

            // Si hay permisos inválidos, devolver un estado 400 (Bad Request)
            if (!invalidPermissions.isEmpty()) {
                response.put("message", "Some permissions are invalid");
                return ResponseEntity.badRequest().body(response);
            }

            // Si todo está bien, devolver un estado 200 (OK)
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            // Manejo de errores generales
            response.put("success", false);
            response.put("error", "An error occurred while checking permissions");
            response.put("details", e.getMessage());
            return ResponseEntity.status(500).body(response);
        }
    }

    @PostMapping("/check-multiple-default")
    public ResponseEntity<Map<String, Object>> checkMultipleDefaultPermissions(
            @RequestBody List<String> permissionNames) {
        Map<String, Object> response = new HashMap<>();
        Map<String, Boolean> permissionResults = new HashMap<>();
        List<String> invalidPermissions = new ArrayList<>();

        try {
            // Iterar sobre cada permiso recibido
            for (String permissionName : permissionNames) {
                try {
                    Permission permission = Permission.valueOf(permissionName); // Convertir a enum
                    boolean hasPermission = aclService.hasPermission(permission); // Verificar permiso
                    permissionResults.put(permissionName, hasPermission);
                } catch (IllegalArgumentException e) {
                    // Si el permiso no es válido, agregarlo a la lista de inválidos
                    permissionResults.put(permissionName, false);
                    invalidPermissions.add(permissionName);
                }
            }

            // Construir la respuesta
            response.put("permissions", permissionResults);
            response.put("invalidPermissions", invalidPermissions);

            // Si hay permisos inválidos, devolver un estado 406 (Not Acceptable)
            if (!invalidPermissions.isEmpty()) {
                response.put("message", "Some permissions are invalid");
                return ResponseEntity.status(406).body(response);
            }

            // Si todo está bien, devolver un estado 200 (OK)
            response.put("success", true);
            return ResponseEntity.ok(response);

        } catch (SecurityException e) {
            // Manejo de errores de seguridad (403 Forbidden)
            response.put("success", false);
            response.put("error", "Access denied");
            response.put("message", e.getMessage());
            return ResponseEntity.status(403).body(response);

        } catch (Exception e) {
            // Manejo de errores generales (500 Internal Server Error)
            response.put("success", false);
            response.put("error", "Internal server error");
            response.put("message", e.getMessage());
            return ResponseEntity.status(500).body(response);
        }
    }

    /**
     * Obtiene todos los roles del sistema desde la base de datos - Solo Admin
     */
    @GetMapping("/roles")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<List<RoleResponseDTO>> getAllRoles() {
        log.debug("Getting all roles from database");
        List<Role> roles = roleRepository.findAllWithPermissions();

        List<RoleResponseDTO> roleResponses = roles.stream()
                .map(this::mapToRoleResponseDTO)
                .collect(Collectors.toList());

        log.debug("Found {} roles", roleResponses.size());
        return ResponseEntity.ok(roleResponses);
    }

    /**
     * Obtiene los permisos de un rol específico desde la base de datos - Solo Admin
     */
    @GetMapping("/roles/{roleId}/permissions")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<List<PermissionResponseDTO>> getRolePermissions(@PathVariable String roleId) {
        log.debug("Getting permissions for role: {}", roleId);

        Role role = roleRepository.findByIdWithPermissions(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

        List<PermissionResponseDTO> permissions = role.getPermissions().stream()
                .map(this::mapToPermissionResponseDTO)
                .collect(Collectors.toList());

        log.debug("Role {} has {} permissions", role.getName(), permissions.size());
        return ResponseEntity.ok(permissions);
    }

    /**
     * MÉTODO LEGACY: Obtiene los permisos de un SystemRole por nombre - Para
     * compatibilidad
     */
    @GetMapping("/system-roles/{role}/permissions")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<Set<Permission>> getSystemRolePermissions(@PathVariable String role) {
        try {
            SystemRole systemRole = SystemRole.valueOf(role.toUpperCase());
            return ResponseEntity.ok(systemRole.getPermissions());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Obtiene los permisos de un rol específico por ID - Solo Admin
     */
    @GetMapping("/roles/{roleId}/permissions-by-id")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<Map<String, Object>> getRolePermissionsByRoleId(@PathVariable String roleId) {
        log.debug("Getting permissions for role ID: {}", roleId);

        try {
            Role role = roleRepository.findByIdWithPermissions(roleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

            List<PermissionResponseDTO> permissions = role.getPermissions().stream()
                    .map(this::mapToPermissionResponseDTO)
                    .collect(Collectors.toList());

            Map<String, Object> response = new HashMap<>();
            response.put("roleId", role.getId());
            response.put("roleName", role.getName());
            response.put("roleDescription", role.getDescription());
            response.put("permissionCount", permissions.size());
            response.put("permissions", permissions);

            log.debug("Role {} has {} permissions", role.getName(), permissions.size());
            return ResponseEntity.ok(response);

        } catch (ResourceNotFoundException e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Role not found");
            errorResponse.put("roleId", roleId);
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Obtiene los permisos de un rol con comparación completa contra todos los
     * permisos disponibles - Solo Admin
     */
    @GetMapping("/roles/{roleId}/permissions-comparison")
    // @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<Map<String, Object>> getRolePermissionsComparison(@PathVariable String roleId) {
        log.debug("Getting permissions comparison for role ID: {}", roleId);

        try {
            // Obtener el rol con sus permisos
            Role role = roleRepository.findByIdWithPermissions(roleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

            // Obtener todos los permisos del rol actual como Set para búsqueda rápida
            Set<String> rolePermissionCodes = role.getPermissions().stream()
                    .map(com.kraken.models.Permission::getCode)
                    .collect(Collectors.toSet());

            // Obtener todos los permisos disponibles desde la base de datos
            List<com.kraken.models.Permission> allPermissionsFromDB = permissionRepository.findAll();

            // Filtrar permisos con datos válidos (excluir nulos críticos)
            allPermissionsFromDB = allPermissionsFromDB.stream()
                    .filter(p -> p.getId() != null && p.getCode() != null)
                    .collect(Collectors.toList());

            // Crear comparación completa de permisos
            List<Map<String, Object>> permissionsComparison = allPermissionsFromDB.stream()
                    .map(permission -> {
                        boolean hasPermission = rolePermissionCodes.contains(permission.getCode());

                        // Obtener información adicional del enum si existe
                        String module = "OTHER";
                        boolean isReadOnly = false;
                        boolean isWritePermission = false;
                        boolean isProfilePermission = false;
                        boolean isDashboardPermission = false;

                        try {
                            Permission enumPermission = Permission.valueOf(permission.getCode());
                            module = enumPermission.getModule();
                            isReadOnly = enumPermission.isReadOnly();
                            isWritePermission = enumPermission.isWritePermission();
                            isProfilePermission = enumPermission.isProfilePermission();
                            isDashboardPermission = enumPermission.isDashboardPermission();
                        } catch (IllegalArgumentException e) {
                            log.debug("Permission code {} not found in enum", permission.getCode());
                        }

                        // Usar código como nombre si name es null
                        String permissionName = permission.getName() != null ? permission.getName() : permission.getCode();

                        Map<String, Object> permissionInfo = new HashMap<>();
                        permissionInfo.put("id", permission.getId());
                        permissionInfo.put("code", permission.getCode());
                        permissionInfo.put("name", permissionName);
                        permissionInfo.put("description", permission.getDescription() != null ? permission.getDescription() : "");
                        permissionInfo.put("module", module);
                        permissionInfo.put("isReadOnly", isReadOnly);
                        permissionInfo.put("isWritePermission", isWritePermission);
                        permissionInfo.put("isProfilePermission", isProfilePermission);
                        permissionInfo.put("isDashboardPermission", isDashboardPermission);
                        permissionInfo.put("hasPermission", hasPermission); // ✅ BANDERA PRINCIPAL

                        return permissionInfo;
                    })
                    .collect(Collectors.toList());

            // Agrupar permisos por módulo con sus banderas
            Map<String, Map<String, Object>> permissionsByModule = permissionsComparison.stream()
                    .collect(Collectors.groupingBy(
                            perm -> (String) perm.get("module"),
                            Collectors.collectingAndThen(
                                    Collectors.toList(),
                                    permissions -> {
                                        Map<String, Object> moduleInfo = new HashMap<>();
                                        moduleInfo.put("permissions", permissions);
                                        moduleInfo.put("totalPermissions", permissions.size());
                                        moduleInfo.put("grantedPermissions", permissions.stream()
                                                .mapToInt(p -> (Boolean) p.get("hasPermission") ? 1 : 0)
                                                .sum());
                                        moduleInfo.put("deniedPermissions", permissions.stream()
                                                .mapToInt(p -> (Boolean) p.get("hasPermission") ? 0 : 1)
                                                .sum());
                                        return moduleInfo;
                                    })));

            // Estadísticas generales
            int totalPermissions = allPermissionsFromDB.size();
            int grantedPermissions = rolePermissionCodes.size();
            int deniedPermissions = totalPermissions - grantedPermissions;
            double coveragePercentage = totalPermissions > 0 ? (double) grantedPermissions / totalPermissions * 100 : 0;

            // Construir respuesta completa
            Map<String, Object> response = new HashMap<>();

            // Información del rol
            response.put("roleInfo", Map.of(
                    "id", role.getId(),
                    "name", role.getName(),
                    "description", role.getDescription(),
                    "createdAt", role.getCreatedAt(),
                    "updatedAt", role.getUpdatedAt()));

            // Estadísticas de permisos
            response.put("permissionStats", Map.of(
                    "totalPermissions", totalPermissions,
                    "grantedPermissions", grantedPermissions,
                    "deniedPermissions", deniedPermissions,
                    "coveragePercentage", Math.round(coveragePercentage * 100.0) / 100.0));

            // Lista completa de permisos con banderas
            response.put("permissionsComparison", permissionsComparison);

            // Permisos agrupados por módulo con estadísticas
            response.put("permissionsByModule", permissionsByModule);

            // Listas separadas para facilidad de uso
            response.put("grantedPermissionCodes", rolePermissionCodes);
            response.put("deniedPermissionCodes", allPermissionsFromDB.stream()
                    .map(com.kraken.models.Permission::getCode)
                    .filter(code -> !rolePermissionCodes.contains(code))
                    .collect(Collectors.toList()));

            log.info("Role {} comparison completed: {}/{} permissions granted ({:.1f}% coverage)",
                    role.getName(), grantedPermissions, totalPermissions, coveragePercentage);

            return ResponseEntity.ok(response);

        } catch (ResourceNotFoundException e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Role not found");
            errorResponse.put("roleId", roleId);
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Versión simplificada que solo devuelve la lista con banderas - Más ligera
     * para el frontend
     */
    @GetMapping("/roles/{roleId}/permissions-flags")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<Map<String, Object>> getRolePermissionsWithFlags(@PathVariable String roleId) {
        log.debug("Getting permissions with flags for role ID: {}", roleId);

        try {
            Role role = roleRepository.findByIdWithPermissions(roleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

            Set<String> rolePermissionCodes = role.getPermissions().stream()
                    .map(com.kraken.models.Permission::getCode)
                    .collect(Collectors.toSet());

            // Solo permisos con banderas simples - Filtrar nulos críticos
            List<Map<String, Object>> permissions = permissionRepository.findAll().stream()
                    .filter(p -> p.getId() != null && p.getCode() != null)
                    .map(permission -> {
                        Map<String, Object> perm = new HashMap<>();
                        perm.put("id", permission.getId());
                        perm.put("code", permission.getCode());
                        // Usar código como nombre si name es null
                        perm.put("name", permission.getName() != null ? permission.getName() : permission.getCode());
                        perm.put("description", permission.getDescription() != null ? permission.getDescription() : "");
                        perm.put("hasPermission", rolePermissionCodes.contains(permission.getCode())); // ✅ BANDERA
                        return perm;
                    })
                    .collect(Collectors.toList());

            Map<String, Object> response = new HashMap<>();
            response.put("roleId", role.getId());
            response.put("roleName", role.getName());
            response.put("permissions", permissions);
            response.put("summary", Map.of(
                    "total", permissions.size(),
                    "granted", rolePermissionCodes.size(),
                    "denied", permissions.size() - rolePermissionCodes.size()));

            return ResponseEntity.ok(response);

        } catch (ResourceNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Actualiza los permisos de un rol específico - Solo Admin
     */
    @PutMapping("/roles/{roleId}/permissions")
    @RequirePermission(Permission.ROLES_EDIT)
    public ResponseEntity<Map<String, Object>> updateRolePermissions(
            @PathVariable String roleId,
            @RequestBody RolePermissionRequestDTO request) {

        log.info("Updating permissions for role ID: {} with action: {}", roleId, request.getAction());

        try {
            Role role = roleRepository.findByIdWithPermissions(roleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

            // Validar que todos los permisos existen
            List<com.kraken.models.Permission> permissionsToProcess = validatePermissions(request.getPermissionIds());

            // Procesar según la acción
            switch (request.getAction().toUpperCase()) {
                case "ADD":
                    addPermissionsToRole(role, permissionsToProcess);
                    break;
                case "REMOVE":
                    removePermissionsFromRole(role, permissionsToProcess);
                    break;
                case "REPLACE":
                    replaceRolePermissions(role, permissionsToProcess);
                    break;
                default:
                    throw new IllegalArgumentException("Invalid action. Use: ADD, REMOVE, or REPLACE");
            }

            Role updatedRole = roleRepository.save(role);

            // Respuesta con información actualizada
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Role permissions updated successfully");
            response.put("roleId", updatedRole.getId());
            response.put("roleName", updatedRole.getName());
            response.put("action", request.getAction().toUpperCase());
            response.put("processedPermissions", request.getPermissionIds().size());
            response.put("totalPermissions", updatedRole.getPermissions().size());

            // Listar permisos actualizados
            List<String> currentPermissionCodes = updatedRole.getPermissions().stream()
                    .map(com.kraken.models.Permission::getCode)
                    .collect(Collectors.toList());
            response.put("currentPermissions", currentPermissionCodes);

            log.info("Successfully updated permissions for role: {}. New total: {}",
                    updatedRole.getName(), updatedRole.getPermissions().size());

            return ResponseEntity.ok(response);

        } catch (ResourceNotFoundException e) {
            return ResponseEntity.notFound().build();
        } catch (IllegalArgumentException e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("error", "Invalid request");
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);
        }
    }

    /**
     * Valida que todos los IDs de permisos existen en la base de datos
     */
    private List<com.kraken.models.Permission> validatePermissions(List<String> permissionIds) {
        List<com.kraken.models.Permission> permissions = new ArrayList<>();

        for (String permissionId : permissionIds) {
            com.kraken.models.Permission permission = permissionRepository.findById(permissionId)
                    .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", permissionId));
            permissions.add(permission);
        }

        return permissions;
    }

    /**
     * Agrega permisos al rol (no duplica si ya existen)
     */
    private void addPermissionsToRole(Role role, List<com.kraken.models.Permission> permissions) {
        Set<com.kraken.models.Permission> currentPermissions = role.getPermissions();

        for (com.kraken.models.Permission permission : permissions) {
            if (!currentPermissions.contains(permission)) {
                currentPermissions.add(permission);
                log.debug("Added permission {} to role {}", permission.getCode(), role.getName());
            } else {
                log.debug("Permission {} already exists in role {}", permission.getCode(), role.getName());
            }
        }
    }

    /**
     * Remueve permisos del rol
     */
    private void removePermissionsFromRole(Role role, List<com.kraken.models.Permission> permissions) {
        Set<com.kraken.models.Permission> currentPermissions = role.getPermissions();

        for (com.kraken.models.Permission permission : permissions) {
            if (currentPermissions.remove(permission)) {
                log.debug("Removed permission {} from role {}", permission.getCode(), role.getName());
            } else {
                log.debug("Permission {} not found in role {}", permission.getCode(), role.getName());
            }
        }
    }

    /**
     * Reemplaza todos los permisos del rol con los nuevos
     */
    private void replaceRolePermissions(Role role, List<com.kraken.models.Permission> permissions) {
        role.getPermissions().clear();
        role.getPermissions().addAll(permissions);
        log.debug("Replaced all permissions for role {}. New count: {}", role.getName(), permissions.size());
    }

    /**
     * Obtiene todos los permisos disponibles en el sistema - Solo Admin
     */
    @GetMapping("/all")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<List<Map<String, Object>>> getAllPermissions() {
        List<Map<String, Object>> permissions = Arrays.stream(Permission.values())
                .map(permission -> {
                    Map<String, Object> permissionMap = new HashMap<>();
                    permissionMap.put("code", permission.name());
                    permissionMap.put("name", permission.getDescription());
                    permissionMap.put("module", permission.getModule());
                    permissionMap.put("isReadOnly", permission.isReadOnly());
                    permissionMap.put("isWritePermission", permission.isWritePermission());
                    permissionMap.put("isProfilePermission", permission.isProfilePermission());
                    permissionMap.put("isDashboardPermission", permission.isDashboardPermission());
                    return permissionMap;
                })
                .collect(Collectors.toList());

        return ResponseEntity.ok(permissions);
    }

    /**
     * Obtiene permisos agrupados por módulo - Solo Admin
     */
    @GetMapping("/by-module")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<Map<String, List<Permission>>> getPermissionsByModule() {
        Map<String, List<Permission>> permissionsByModule = Arrays.stream(Permission.values())
                .collect(Collectors.groupingBy(Permission::getModule));

        return ResponseEntity.ok(permissionsByModule);
    }

    /**
     * Obtiene la auditoría de permisos - Solo Admin (acceso a logs)
     */
    @GetMapping("/audit")
    @RequirePermission(Permission.LOGS_INDEX)
    public ResponseEntity<Page<PermissionAudit>> getPermissionAudit(Pageable pageable) {
        Page<PermissionAudit> auditLog = permissionAuditRepository.findAll(pageable);
        return ResponseEntity.ok(auditLog);
    }

    /**
     * Obtiene la auditoría de permisos de un usuario específico - Solo Admin
     */
    @GetMapping("/audit/user/{userId}")
    @RequirePermission(Permission.LOGS_INDEX)
    public ResponseEntity<Page<PermissionAudit>> getUserPermissionAudit(
            @PathVariable String userId, Pageable pageable) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        Page<PermissionAudit> auditLog = permissionAuditRepository.findByUserOrderByCreatedAtDesc(user, pageable);
        return ResponseEntity.ok(auditLog);
    }

    /**
     * Obtiene estadísticas de uso de permisos - Solo Admin
     */
    @GetMapping("/stats")
    @RequirePermission(Permission.LOGS_INDEX)
    public ResponseEntity<Map<String, Object>> getPermissionStats() {
        var currentUser = securityUtils.getCurrentAuthenticatedUser();
        Set<Permission> userPermissions = aclService.getUserPermissions(currentUser);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalPermissions", Permission.values().length);
        stats.put("userPermissions", userPermissions.size());
        stats.put("permissionsByModule", Arrays.stream(Permission.values())
                .collect(Collectors.groupingBy(
                        Permission::getModule,
                        Collectors.counting())));
        stats.put("readOnlyCount", Arrays.stream(Permission.values())
                .mapToLong(p -> p.isReadOnly() ? 1 : 0)
                .sum());
        stats.put("writePermissionCount", Arrays.stream(Permission.values())
                .mapToLong(p -> p.isWritePermission() ? 1 : 0)
                .sum());

        return ResponseEntity.ok(stats);
    }

    /**
     * Verifica múltiples permisos de una vez
     */
    @PostMapping("/check-multiple")
    public ResponseEntity<Map<String, Boolean>> checkMultiplePermissions(
            @RequestBody List<String> permissionNames) {
        Map<String, Boolean> results = permissionNames.stream()
                .collect(Collectors.toMap(
                        permissionName -> permissionName,
                        permissionName -> {
                            try {
                                Permission perm = Permission.valueOf(permissionName);
                                return aclService.hasPermission(perm);
                            } catch (IllegalArgumentException e) {
                                return false;
                            }
                        }));

        return ResponseEntity.ok(results);
    }

    /**
     * Obtiene permisos del usuario actual agrupados por módulo
     */
    @GetMapping("/current-user/by-module")
    public ResponseEntity<Map<String, List<Permission>>> getCurrentUserPermissionsByModule() {
        var currentUser = securityUtils.getCurrentAuthenticatedUser();
        Set<Permission> permissions = aclService.getUserPermissions(currentUser);

        Map<String, List<Permission>> permissionsByModule = permissions.stream()
                .collect(Collectors.groupingBy(Permission::getModule));

        return ResponseEntity.ok(permissionsByModule);
    }

    /**
     * ENDPOINT TEMPORAL PARA DEBUG - Verificar permisos del usuario actual
     */
    @GetMapping("/debug/current-user-permissions")
    public ResponseEntity<Map<String, Object>> debugCurrentUserPermissions() {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();

        Map<String, Object> debug = new HashMap<>();
        debug.put("username", currentUser.getUsername());
        debug.put("userId", currentUser.getId());

        // Roles del usuario
        List<Map<String, Object>> rolesInfo = currentUser.getRoles().stream()
                .map(role -> {
                    Map<String, Object> roleInfo = new HashMap<>();
                    roleInfo.put("id", role.getId());
                    roleInfo.put("name", role.getName());
                    roleInfo.put("permissionsCount", role.getPermissions().size());

                    // Listar permisos del rol
                    List<String> permissionCodes = role.getPermissions().stream()
                            .map(com.kraken.models.Permission::getCode)
                            .collect(Collectors.toList());
                    roleInfo.put("permissions", permissionCodes);

                    return roleInfo;
                })
                .collect(Collectors.toList());

        debug.put("roles", rolesInfo);

        // Verificar específicamente el permiso ROLES_INDEX
        boolean hasRolesIndex = aclService.hasPermission(Permission.ROLES_INDEX);
        debug.put("hasROLES_INDEX", hasRolesIndex);

        // Todos los permisos del usuario
        Set<Permission> userPermissions = aclService.getUserPermissions(currentUser);
        debug.put("allUserPermissions", userPermissions.stream()
                .map(Permission::name)
                .collect(Collectors.toList()));

        return ResponseEntity.ok(debug);
    }

    // Métodos auxiliares para mapear entidades a DTOs
    private RoleResponseDTO mapToRoleResponseDTO(Role role) {
        try {
            log.debug("Mapping role: {} with {} permissions", role.getName(), role.getPermissions().size());

            List<PermissionResponseDTO> permissions = role.getPermissions().stream()
                    .map(this::mapToPermissionResponseDTO)
                    .collect(Collectors.toList());

            return RoleResponseDTO.builder()
                    .id(role.getId())
                    .name(role.getName())
                    .description(role.getDescription())
                    .createdAt(role.getCreatedAt())
                    .updatedAt(role.getUpdatedAt()) // Asegúrate de que existe en Role
                    .permissionCount(role.getPermissions().size())
                    .permissions(permissions) // Lista de PermissionResponseDTO
                    .build();

        } catch (Exception e) {
            log.error("Error mapping role {}: {}", role.getName(), e.getMessage(), e);
            throw e;
        }
    }

    private PermissionResponseDTO mapToPermissionResponseDTO(com.kraken.models.Permission permission) {
        // Intentar obtener información adicional del enum Permission si existe
        String module = "OTHER";
        boolean isReadOnly = false;
        boolean isWritePermission = false;

        try {
            Permission enumPermission = Permission.valueOf(permission.getCode());
            module = enumPermission.getModule();
            isReadOnly = enumPermission.isReadOnly();
            isWritePermission = enumPermission.isWritePermission();
        } catch (IllegalArgumentException e) {
            log.warn("Permission code {} not found in enum", permission.getCode());
        }

        return PermissionResponseDTO.builder()
                .id(permission.getId())
                .code(permission.getCode())
                .name(permission.getName() != null ? permission.getName() : permission.getCode())
                .description(permission.getDescription() != null ? permission.getDescription() : "")
                .module(module)
                .isReadOnly(isReadOnly)
                .isWritePermission(isWritePermission)
                .build();
    }

    /**
     * Sincroniza completamente los permisos de un rol - Solo Admin
     * Este método reemplaza TODOS los permisos del rol con los proporcionados
     */
    @PutMapping("/roles/{roleId}/permissions/sync")
    @CheckOrganizationActive
    @RequirePermission(Permission.ROLES_EDIT)
    public ResponseEntity<Map<String, Object>> syncRolePermissions(
            @PathVariable String roleId,
            @RequestBody SyncRolePermissionsRequestDTO request) {

        log.info("Syncing permissions for role ID: {} with {} permissions", roleId, request.getPermissionIds().size());

        try {
            // Validar que el roleId coincida con el de la URL
            if (!roleId.equals(request.getRoleId())) {
                throw new IllegalArgumentException("Role ID in URL does not match request body");
            }

            // Obtener el rol con sus permisos actuales
            Role role = roleRepository.findByIdWithPermissions(roleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

            // Capturar permisos actuales para comparación
            Set<String> currentPermissionIds = role.getPermissions().stream()
                    .map(com.kraken.models.Permission::getId)
                    .collect(Collectors.toSet());

            Set<String> currentPermissionCodes = role.getPermissions().stream()
                    .map(com.kraken.models.Permission::getCode)
                    .collect(Collectors.toSet());

            // Validar que todos los nuevos permisos existen
            List<com.kraken.models.Permission> newPermissions = validatePermissions(request.getPermissionIds());

            Set<String> newPermissionIds = request.getPermissionIds().stream()
                    .collect(Collectors.toSet());

            Set<String> newPermissionCodes = newPermissions.stream()
                    .map(com.kraken.models.Permission::getCode)
                    .collect(Collectors.toSet());

            // Calcular diferencias
            Set<String> permissionsToAdd = new HashSet<>(newPermissionIds);
            permissionsToAdd.removeAll(currentPermissionIds);

            Set<String> permissionsToRemove = new HashSet<>(currentPermissionIds);
            permissionsToRemove.removeAll(newPermissionIds);

            Set<String> permissionsToKeep = new HashSet<>(currentPermissionIds);
            permissionsToKeep.retainAll(newPermissionIds);

            log.info("Role {} sync analysis: {} to add, {} to remove, {} to keep",
                    role.getName(), permissionsToAdd.size(), permissionsToRemove.size(), permissionsToKeep.size());

            // SINCRONIZACIÓN COMPLETA: Reemplazar todos los permisos
            role.getPermissions().clear(); // Eliminar todos los permisos actuales
            role.getPermissions().addAll(newPermissions); // Agregar los nuevos permisos

            // Guardar cambios
            Role updatedRole = roleRepository.save(role);

            // Preparar respuesta detallada
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Role permissions synchronized successfully");
            response.put("roleId", updatedRole.getId());
            response.put("roleName", updatedRole.getName());
            response.put("reason", request.getReason());

            // Estadísticas de la sincronización
            Map<String, Object> syncStats = new HashMap<>();
            syncStats.put("totalPermissionsBefore", currentPermissionIds.size());
            syncStats.put("totalPermissionsAfter", updatedRole.getPermissions().size());
            syncStats.put("permissionsAdded", permissionsToAdd.size());
            syncStats.put("permissionsRemoved", permissionsToRemove.size());
            syncStats.put("permissionsKept", permissionsToKeep.size());
            response.put("syncStats", syncStats);

            // Detalles de cambios
            Map<String, Object> changes = new HashMap<>();

            // Permisos agregados
            List<String> addedPermissionCodes = newPermissions.stream()
                    .filter(p -> !currentPermissionCodes.contains(p.getCode()))
                    .map(com.kraken.models.Permission::getCode)
                    .collect(Collectors.toList());
            changes.put("added", addedPermissionCodes);

            // Permisos removidos
            List<String> removedPermissionCodes = role.getPermissions().stream()
                    .map(com.kraken.models.Permission::getCode)
                    .filter(code -> !newPermissionCodes.contains(code))
                    .collect(Collectors.toList());

            // Como ya reemplazamos, necesitamos calcular los removidos diferente
            removedPermissionCodes = currentPermissionCodes.stream()
                    .filter(code -> !newPermissionCodes.contains(code))
                    .collect(Collectors.toList());
            changes.put("removed", removedPermissionCodes);

            // Permisos que se mantuvieron
            List<String> keptPermissionCodes = newPermissionCodes.stream()
                    .filter(currentPermissionCodes::contains)
                    .collect(Collectors.toList());
            changes.put("kept", keptPermissionCodes);

            response.put("changes", changes);

            // Estado final
            List<String> finalPermissionCodes = updatedRole.getPermissions().stream()
                    .map(com.kraken.models.Permission::getCode)
                    .collect(Collectors.toList());
            response.put("finalPermissions", finalPermissionCodes);

            log.info("Successfully synchronized permissions for role: {}. Final count: {} (was: {})",
                    updatedRole.getName(), updatedRole.getPermissions().size(), currentPermissionIds.size());

            // Log detallado de cambios
            if (!addedPermissionCodes.isEmpty()) {
                log.info("Added permissions: {}", addedPermissionCodes);
            }
            if (!removedPermissionCodes.isEmpty()) {
                log.info("Removed permissions: {}", removedPermissionCodes);
            }

            return ResponseEntity.ok(response);

        } catch (ResourceNotFoundException e) {
            log.error("Role not found: {}", roleId);
            return ResponseEntity.notFound().build();
        } catch (IllegalArgumentException e) {
            log.error("Invalid sync request: {}", e.getMessage());
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("error", "Invalid request");
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);
        } catch (Exception e) {
            log.error("Error syncing permissions for role {}: {}", roleId, e.getMessage(), e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("error", "Internal server error");
            errorResponse.put("message", "Failed to sync role permissions");
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

    /**
     * Método alternativo con análisis previo (sin ejecutar cambios)
     */
    @PostMapping("/roles/{roleId}/permissions/sync-preview")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<Map<String, Object>> previewRolePermissionsSync(
            @PathVariable String roleId,
            @RequestBody SyncRolePermissionsRequestDTO request) {

        log.info("Previewing permission sync for role ID: {}", roleId);

        try {
            Role role = roleRepository.findByIdWithPermissions(roleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

            Set<String> currentPermissionIds = role.getPermissions().stream()
                    .map(com.kraken.models.Permission::getId)
                    .collect(Collectors.toSet());

            Set<String> currentPermissionCodes = role.getPermissions().stream()
                    .map(com.kraken.models.Permission::getCode)
                    .collect(Collectors.toSet());

            // Validar nuevos permisos
            List<com.kraken.models.Permission> newPermissions = validatePermissions(request.getPermissionIds());

            Set<String> newPermissionIds = request.getPermissionIds().stream()
                    .collect(Collectors.toSet());

            Set<String> newPermissionCodes = newPermissions.stream()
                    .map(com.kraken.models.Permission::getCode)
                    .collect(Collectors.toSet());

            // Calcular cambios
            Set<String> toAdd = new HashSet<>(newPermissionCodes);
            toAdd.removeAll(currentPermissionCodes);

            Set<String> toRemove = new HashSet<>(currentPermissionCodes);
            toRemove.removeAll(newPermissionCodes);

            Set<String> toKeep = new HashSet<>(currentPermissionCodes);
            toKeep.retainAll(newPermissionCodes);

            Map<String, Object> preview = new HashMap<>();
            preview.put("roleId", role.getId());
            preview.put("roleName", role.getName());
            preview.put("currentPermissionCount", currentPermissionCodes.size());
            preview.put("newPermissionCount", newPermissionCodes.size());

            Map<String, Object> changes = new HashMap<>();
            changes.put("toAdd", toAdd);
            changes.put("toRemove", toRemove);
            changes.put("toKeep", toKeep);
            changes.put("addCount", toAdd.size());
            changes.put("removeCount", toRemove.size());
            changes.put("keepCount", toKeep.size());

            preview.put("changes", changes);
            preview.put("hasChanges", !toAdd.isEmpty() || !toRemove.isEmpty());

            return ResponseEntity.ok(preview);

        } catch (ResourceNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/roles/id-by-name")
    public ResponseEntity<Map<String, Object>> getRoleIdByName(@RequestParam String roleName) {
        log.debug("Getting role ID for role name: {}", roleName);

        try {
            Role role = roleRepository.findByName(roleName)
                    .orElseThrow(() -> new ResourceNotFoundException("Role", "name", roleName));

            // Construir la respuesta
            Map<String, Object> response = new HashMap<>();
            response.put("roleId", role.getId());
            response.put("roleName", role.getName());
            response.put("roleDescription", role.getDescription());

            return ResponseEntity.ok(response);

        } catch (ResourceNotFoundException e) {
            log.error("Role not found: {}", roleName);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Role not found");
            errorResponse.put("roleName", roleName);
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.status(404).body(errorResponse);
        } catch (Exception e) {
            log.error("Error retrieving role ID for role name {}: {}", roleName, e.getMessage());
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Internal server error");
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

    /**
     * Obtiene la comparación de permisos para el usuario autenticado
     */
    @GetMapping("/user-permissions-comparison")
    public ResponseEntity<Map<String, Object>> getMyPermissionsComparison() {
        log.debug("Getting permissions comparison for current authenticated user");
        try {
            User currentUser = securityUtils.getCurrentAuthenticatedUser();
            // Obtener todos los permisos de los roles del usuario
            Set<String> userPermissionCodes = currentUser.getRoles().stream()
                    .flatMap(role -> role.getPermissions().stream())
                    .map(com.kraken.models.Permission::getCode)
                    .collect(Collectors.toSet());

            // Obtener todos los permisos disponibles desde la base de datos
            List<com.kraken.models.Permission> allPermissionsFromDB = permissionRepository.findAll();

            // Filtrar permisos con datos válidos (excluir nulos críticos)
            allPermissionsFromDB = allPermissionsFromDB.stream()
                    .filter(p -> p.getId() != null && p.getCode() != null)
                    .collect(Collectors.toList());

            // Crear comparación completa de permisos
            List<Map<String, Object>> permissionsComparison = allPermissionsFromDB.stream()
                    .map(permission -> {
                        boolean hasPermission = userPermissionCodes.contains(permission.getCode());

                        // Obtener información adicional del enum si existe
                        String module = "OTHER";
                        boolean isReadOnly = false;
                        boolean isWritePermission = false;
                        boolean isProfilePermission = false;
                        boolean isDashboardPermission = false;
                        try {
                            Permission enumPermission = Permission.valueOf(permission.getCode());
                            module = enumPermission.getModule();
                            isReadOnly = enumPermission.isReadOnly();
                            isWritePermission = enumPermission.isWritePermission();
                            isProfilePermission = enumPermission.isProfilePermission();
                            isDashboardPermission = enumPermission.isDashboardPermission();
                        } catch (IllegalArgumentException e) {
                            log.debug("Permission code {} not found in enum", permission.getCode());
                        }

                        // Usar código como nombre si name es null
                        String permissionName = permission.getName() != null ? permission.getName() : permission.getCode();

                        Map<String, Object> permissionInfo = new HashMap<>();
                        permissionInfo.put("id", permission.getId());
                        permissionInfo.put("code", permission.getCode());
                        permissionInfo.put("name", permissionName);
                        permissionInfo.put("description", permission.getDescription() != null ? permission.getDescription() : "");
                        permissionInfo.put("module", module);
                        permissionInfo.put("isReadOnly", isReadOnly);
                        permissionInfo.put("isWritePermission", isWritePermission);
                        permissionInfo.put("isProfilePermission", isProfilePermission);
                        permissionInfo.put("isDashboardPermission", isDashboardPermission);
                        permissionInfo.put("hasPermission", hasPermission);
                        return permissionInfo;
                    })
                    .collect(Collectors.toList());

            // Agrupar permisos por módulo con sus banderas
            Map<String, Map<String, Object>> permissionsByModule = permissionsComparison.stream()
                    .collect(Collectors.groupingBy(
                            perm -> (String) perm.get("module"),
                            Collectors.collectingAndThen(
                                    Collectors.toList(),
                                    permissions -> {
                                        Map<String, Object> moduleInfo = new HashMap<>();
                                        moduleInfo.put("permissions", permissions);
                                        moduleInfo.put("totalPermissions", permissions.size());
                                        moduleInfo.put("grantedPermissions", permissions.stream()
                                                .mapToInt(p -> (Boolean) p.get("hasPermission") ? 1 : 0)
                                                .sum());
                                        moduleInfo.put("deniedPermissions", permissions.stream()
                                                .mapToInt(p -> (Boolean) p.get("hasPermission") ? 0 : 1)
                                                .sum());
                                        return moduleInfo;
                                    })));

            // Estadísticas generales
            int totalPermissions = allPermissionsFromDB.size();
            int grantedPermissions = userPermissionCodes.size();
            int deniedPermissions = totalPermissions - grantedPermissions;
            double coveragePercentage = totalPermissions > 0 ? (double) grantedPermissions / totalPermissions * 100 : 0;

            // Construir respuesta completa
            Map<String, Object> response = new HashMap<>();

            // Información del usuario
            response.put("userInfo", Map.of(
                    "id", currentUser.getId(),
                    "username", currentUser.getUsername(),
                    "email", currentUser.getEmail()));

            // Estadísticas de permisos
            response.put("permissionStats", Map.of(
                    "totalPermissions", totalPermissions,
                    "grantedPermissions", grantedPermissions,
                    "deniedPermissions", deniedPermissions,
                    "coveragePercentage", Math.round(coveragePercentage * 100.0) / 100.0));

            // Lista completa de permisos con banderas
            response.put("permissionsComparison", permissionsComparison);

            // Permisos agrupados por módulo con estadísticas
            response.put("permissionsByModule", permissionsByModule);

            // Listas separadas para facilidad de uso
            response.put("grantedPermissionCodes", userPermissionCodes);
            response.put("deniedPermissionCodes", allPermissionsFromDB.stream()
                    .map(com.kraken.models.Permission::getCode)
                    .filter(code -> !userPermissionCodes.contains(code))
                    .collect(Collectors.toList()));

            log.info("User {} comparison completed: {}/{} permissions granted ({:.1f}% coverage)",
                    currentUser.getUsername(), grantedPermissions, totalPermissions, coveragePercentage);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "User not found or error");
            errorResponse.put("message", e.getMessage());
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

        /**
     * Endpoint liviano: Devuelve solo los códigos de permisos del usuario autenticado
     */
    @GetMapping("/me/permissions")
    public ResponseEntity<Set<String>> getMyPermissionCodes() {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        Set<String> permissions = currentUser.getRoles().stream()
            .flatMap(role -> role.getPermissions().stream())
            .map(com.kraken.models.Permission::getCode)
            .collect(Collectors.toSet());
        return ResponseEntity.ok(permissions);
    }
}