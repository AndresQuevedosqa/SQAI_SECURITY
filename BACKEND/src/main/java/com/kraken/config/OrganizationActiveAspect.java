package com.kraken.config;

import com.kraken.annotations.CheckOrganizationActive;
import com.kraken.exceptions.InactiveOrganizationException;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.repositories.OrganizationRepository;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import jakarta.annotation.PostConstruct;

/**
 * Aspecto que valida que la organización del usuario autenticado esté activa
 * antes de permitir acceso a métodos anotados con @CheckOrganizationActive.
 * 
 * Permite acceso sin validación a usuarios con roles ADMIN o SUPER-ADMIN.
 */
@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
public class OrganizationActiveAspect {

    private final SecurityUtils securityUtils;
    private final OrganizationRepository organizationRepository;

    @PostConstruct
    public void init() {
        // Aspect inicializado
    }

    /**
     * Valida que la organización del usuario esté activa antes de ejecutar
     * el método anotado con @CheckOrganizationActive.
     * 
     * @param joinPoint Punto de unión del método interceptado
     * @throws InactiveOrganizationException Si la organización está inactiva
     *                                       y el usuario no es ADMIN/SUPER-ADMIN
     */
    @Before("@annotation(com.kraken.annotations.CheckOrganizationActive)")
    @Transactional(readOnly = true)
    public void validateOrganizationActive(JoinPoint joinPoint) {
        try {
            // 1. Obtener el usuario autenticado
            User currentUser = securityUtils.getCurrentAuthenticatedUser();

            // 2. Verificar si el usuario es ADMIN o SUPER-ADMIN
            if (isAdminOrSuperAdmin()) {
                return;
            }

            // 3. Obtener la organización por defecto del usuario
            Organization userOrganization = currentUser.getDefaultOrganization();
            
            if (userOrganization == null) {
                log.warn("⚠️ Usuario {} no tiene organización por defecto", currentUser.getUsername());
                throw new InactiveOrganizationException(
                    "No tienes permisos para acceder a este módulo, la organización actual está inactiva");
            }

            // 4. Verificar si la organización está activa
            if (!isOrganizationActive(userOrganization.getId())) {
                log.warn("❌ Usuario {} intentó acceder con organización inactiva: {}", 
                    currentUser.getUsername(), userOrganization.getId());
                throw new InactiveOrganizationException(
                    "No tienes permisos para acceder a este módulo, la organización actual está inactiva");
            }

        } catch (InactiveOrganizationException e) {
            throw e;
        } catch (Exception e) {
            log.error("❌ Error al validar el estado de la organización", e);
            throw new InactiveOrganizationException(
                "No tienes permisos para acceder a este módulo, la organización actual está inactiva");
        }
    }

    /**
     * Verifica si el usuario actual tiene rol ADMIN o SUPER-ADMIN
     * Obtiene los roles del objeto User cargado desde BD, no del SecurityContext
     * 
     * @return true si el usuario es ADMIN o SUPER-ADMIN, false en caso contrario
     */
    private boolean isAdminOrSuperAdmin() {
        try {
            // Obtener el usuario autenticado (ya tiene los roles cargados desde BD)
            User currentUser = securityUtils.getCurrentAuthenticatedUser();
            
            if (currentUser == null || currentUser.getRoles() == null || currentUser.getRoles().isEmpty()) {
                return false;
            }

            return currentUser.getRoles().stream()
                .map(role -> role.getName().toUpperCase())
                .anyMatch(roleName -> 
                    roleName.contains("ADMIN") || 
                    roleName.contains("SUPER")
                );
        } catch (Exception e) {
            log.warn("Error al verificar si es admin: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Verifica si la organización con el ID especificado está activa
     * 
     * @param organizationId ID de la organización a verificar
     * @return true si la organización está activa, false en caso contrario
     */
    @Transactional(readOnly = true)
    private boolean isOrganizationActive(String organizationId) {
        return organizationRepository.findById(organizationId)
            .map(org -> org.getActive() != null && org.getActive() != 0)
            .orElse(false);
    }
}

