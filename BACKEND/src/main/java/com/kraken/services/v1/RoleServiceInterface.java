package com.kraken.services.v1;

import com.kraken.dto.requests.v1.RoleRequestDTO;
import com.kraken.dto.responses.v1.RoleResponseDTO;
import com.kraken.enums.Permission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
/**
 * Interfaz de servicio para la gestión de roles
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones de negocio relacionadas con los roles de usuario y la asignación de permisos.
 * Esta interfaz asegura consistencia en la definición de operaciones sobre roles y permisos, separando el contrato de la implementación
 */

public interface RoleServiceInterface {
    RoleResponseDTO createRole(RoleRequestDTO roleDTO);
    RoleResponseDTO getRoleById(String id);
    Page<RoleResponseDTO> getAllRoles(Pageable pageable);
    RoleResponseDTO updateRole(String id, RoleRequestDTO roleDTO);
    void deleteRole(String id);
    RoleResponseDTO addPermissionToRole(String roleId, String permissionId);
    RoleResponseDTO removePermissionFromRole(String roleId, String permissionId);
     Page<Permission> getAllPermissions(Pageable pageable);    
    Page<Permission> getRolePermissions(String roleId, Pageable pageable);
}