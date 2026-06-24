package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.RoleRequestDTO;
import com.kraken.dto.responses.v1.RoleResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.RoleServiceInterface;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

/**
 * Controlador REST para la gestión de roles y sus permisos.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Listar todos los roles con paginación.</li>
 *   <li>Consultar un rol específico por su ID.</li>
 *   <li>Crear un nuevo rol.</li>
 *   <li>Actualizar un rol existente.</li>
 *   <li>Eliminar un rol por su ID.</li>
 *   <li>Asignar un permiso a un rol.</li>
 *   <li>Remover un permiso de un rol.</li>
 *   <li>Listar todos los permisos disponibles en el sistema.</li>
 *   <li>Obtener los permisos asociados a un rol específico.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleServiceInterface roleService;

    @GetMapping
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<Page<RoleResponseDTO>> getAllRoles(Pageable pageable) {
        return ResponseEntity.ok(roleService.getAllRoles(pageable));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<RoleResponseDTO> getRoleById(@PathVariable String id) {
        return ResponseEntity.ok(roleService.getRoleById(id));
    }

    @PostMapping
    @RequirePermission(Permission.ROLES_CREATE)
    public ResponseEntity<RoleResponseDTO> createRole(@Valid @RequestBody RoleRequestDTO roleDTO) {
        return ResponseEntity.ok(roleService.createRole(roleDTO));
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.ROLES_EDIT)
    public ResponseEntity<RoleResponseDTO> updateRole(@PathVariable String id, @Valid @RequestBody RoleRequestDTO roleDTO) {
        return ResponseEntity.ok(roleService.updateRole(id, roleDTO));
    }

    @DeleteMapping("/{id}")
    @RequirePermission(Permission.ROLES_DELETE)
    public ResponseEntity<Void> deleteRole(@PathVariable String id) {
        roleService.deleteRole(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{roleId}/permissions/{permissionId}")
    @RequirePermission(Permission.ROLES_EDIT)
    public ResponseEntity<RoleResponseDTO> addPermissionToRole(
            @PathVariable String roleId, 
            @PathVariable String permissionId) {
        return ResponseEntity.ok(roleService.addPermissionToRole(roleId, permissionId));
    }

    @DeleteMapping("/{roleId}/permissions/{permissionId}")
    @RequirePermission(Permission.ROLES_EDIT)
    public ResponseEntity<RoleResponseDTO> removePermissionFromRole(
            @PathVariable String roleId, 
            @PathVariable String permissionId) {
        return ResponseEntity.ok(roleService.removePermissionFromRole(roleId, permissionId));
    }

    @GetMapping("/permissions")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<Page<Permission>> getAllPermissions(Pageable pageable) {
        // Método para listar todos los permisos disponibles
        return ResponseEntity.ok(roleService.getAllPermissions(pageable));
    }

    @GetMapping("/{roleId}/permissions")
    @RequirePermission(Permission.ROLES_INDEX)
    public ResponseEntity<Page<Permission>> getRolePermissions(@PathVariable String roleId, Pageable pageable) {
        // Método para obtener los permisos específicos de un rol
        return ResponseEntity.ok(roleService.getRolePermissions(roleId, pageable));
    }
}