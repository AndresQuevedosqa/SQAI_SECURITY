package com.kraken.services.v1;

import com.kraken.enums.Permission;
import com.kraken.models.User;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AclService {

    private final SecurityUtils securityUtils;

    /**
     * Verifica si el usuario actual tiene el permiso especificado
     */
    @Transactional(readOnly = true)
    public boolean hasPermission(Permission permission) {
        try {
            User currentUser = securityUtils.getCurrentAuthenticatedUser();
            log.debug("Checking permission {} for user: {}", permission.name(), currentUser.getUsername());
            return hasPermission(currentUser, permission);
        } catch (Exception e) {
            log.warn("Error checking permission for current user: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Verifica si un usuario específico tiene el permiso
     */
    @Transactional(readOnly = true)
    public boolean hasPermission(User user, Permission permission) {
        if (hasSuperAdminRole(user)) {
            log.info("✅ Super Admin bypass for user {} on permission {}", user.getUsername(), permission.name());
            return true;
        }

        Set<Permission> userPermissions = getUserPermissions(user);
        boolean hasPermission = userPermissions.contains(permission);

        log.debug("User {} has {} permissions total. Permission {} is {}", 
                user.getUsername(), 
                userPermissions.size(), 
                permission.name(), 
                hasPermission ? "GRANTED" : "DENIED");

        return hasPermission;
    }

    /**
     * Obtiene todos los permisos de un usuario DESDE LA BASE DE DATOS
     */
    @Transactional(readOnly = true)
    public Set<Permission> getUserPermissions(User user) {
        log.info("👤 Getting permissions for user: {} with {} roles", 
                user.getUsername(), user.getRoles().size());

        Set<Permission> permissions = user.getRoles().stream()
                .peek(role -> log.info("   - Role: {} with {} permissions", 
                        role.getName(), role.getPermissions().size()))
                .flatMap(role -> role.getPermissions().stream())
                .peek(perm -> log.debug("      * Permission code: {}", perm.getCode()))
                .map(permissionEntity -> {
                    try {
                        return Permission.valueOf(permissionEntity.getCode());
                    } catch (IllegalArgumentException e) {
                        log.warn("Unknown permission code in database: {}", permissionEntity.getCode());
                        return null;
                    }
                })
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        
        log.info("✅ Final permissions for {}: {}", user.getUsername(), 
                permissions.stream().map(Permission::name).collect(Collectors.joining(", ")));
        
        return permissions;
    }

    /**
     * Verifica si el usuario tiene cualquiera de los permisos especificados
     */
    @Transactional(readOnly = true)
    public boolean hasAnyPermission(Permission... permissions) {
        log.info("🔍 Checking if user has ANY of permissions: {}", java.util.Arrays.toString(permissions));
        
        try {
            User currentUser = securityUtils.getCurrentAuthenticatedUser();
            log.info("   Current user: {}", currentUser.getUsername());

            if (hasSuperAdminRole(currentUser)) {
                log.info("✅ Super Admin bypass for user {} (hasAnyPermission)", currentUser.getUsername());
                return true;
            }
            
            Set<Permission> userPermissions = getUserPermissions(currentUser);
            
            for (Permission permission : permissions) {
                if (userPermissions.contains(permission)) {
                    log.info("✅ Found required permission: {}", permission.name());
                    return true;
                }
                log.info("❌ Missing permission: {}", permission.name());
            }
            
            log.warn("⚠️ No required permissions found from: {}", java.util.Arrays.toString(permissions));
            return false;
            
        } catch (Exception e) {
            log.error("❌ Error checking any permission: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * Verifica si el usuario tiene todos los permisos especificados
     */
    @Transactional(readOnly = true)
    public boolean hasAllPermissions(Permission... permissions) {
        log.debug("Checking if user has ALL permissions: {}", java.util.Arrays.toString(permissions));
        
        try {
            User currentUser = securityUtils.getCurrentAuthenticatedUser();

            if (hasSuperAdminRole(currentUser)) {
                log.info("✅ Super Admin bypass for user {} (hasAllPermissions)", currentUser.getUsername());
                return true;
            }

            Set<Permission> userPermissions = getUserPermissions(currentUser);
            
            for (Permission permission : permissions) {
                if (!userPermissions.contains(permission)) {
                    log.debug("Missing permission: {}", permission.name());
                    return false;
                }
            }
            
            return true;
            
        } catch (Exception e) {
            log.warn("Error checking all permissions: {}", e.getMessage());
            return false;
        }
    }

    private boolean hasSuperAdminRole(User user) {
        if (user == null || user.getRoles() == null) {
            return false;
        }

        return user.getRoles().stream()
                .map(role -> role != null ? role.getName() : null)
                .filter(name -> name != null && !name.isBlank())
                .map(name -> name.toUpperCase(Locale.ROOT).replace("_", "").replace(" ", ""))
                .anyMatch(normalized -> normalized.equals("SUPERADMIN"));
    }
}