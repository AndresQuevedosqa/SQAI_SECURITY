package com.kraken.services.v1;

import com.kraken.dto.requests.v1.RoleRequestDTO;
import com.kraken.dto.responses.v1.RoleResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.*;
import com.kraken.repositories.*;
import com.kraken.utilities.DTOMapper;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RoleService implements RoleServiceInterface {
    
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final DTOMapper mapper;

    @Override
    @Transactional
    public RoleResponseDTO createRole(RoleRequestDTO roleDTO) {
        if (roleRepository.existsByName(roleDTO.getName())) {
           throw new IllegalArgumentException("Role name already exists: " + roleDTO.getName());
        }

        Role role = mapper.toRole(roleDTO);
        
        // Agregar permisos si se proporcionan en el DTO
        if (roleDTO.getPermissionIds() != null && !roleDTO.getPermissionIds().isEmpty()) {
            Set<com.kraken.models.Permission> permissions = roleDTO.getPermissionIds().stream()
                    .map(permissionId -> permissionRepository.findById(permissionId)
                            .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", permissionId)))
                    .collect(Collectors.toSet());
            role.setPermissions(permissions);
        }
        
        Role savedRole = roleRepository.save(role);
        return mapper.toRoleResponseDTO(savedRole);
    }

    @Override
    @Transactional(readOnly = true)
    public RoleResponseDTO getRoleById(String id) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", id));
        return mapper.toRoleResponseDTO(role);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RoleResponseDTO> getAllRoles(Pageable pageable) {
        return roleRepository.findAll(pageable)
                .map(mapper::toRoleResponseDTO);
    }

    @Override
    @Transactional
    public RoleResponseDTO updateRole(String id, RoleRequestDTO roleDTO) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", id));

        // Validar que el nombre no exista en otro rol
        if (!role.getName().equals(roleDTO.getName()) && 
            roleRepository.existsByName(roleDTO.getName())) {
           throw new IllegalArgumentException("Role name already exists: " + roleDTO.getName());
        }

        // Actualizar campos básicos
        role.setName(roleDTO.getName());
        role.setDescription(roleDTO.getDescription());

        // Actualizar permisos si se proporcionan
        if (roleDTO.getPermissionIds() != null) {
            // Limpiar permisos existentes
            if (role.getPermissions() == null) {
                role.setPermissions(new HashSet<>());
            } else {
                role.getPermissions().clear();
            }
            
            if (!roleDTO.getPermissionIds().isEmpty()) {
                Set<com.kraken.models.Permission> permissions = roleDTO.getPermissionIds().stream()
                        .map(permissionId -> permissionRepository.findById(permissionId)
                                .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", permissionId)))
                        .collect(Collectors.toSet());
                role.getPermissions().addAll(permissions);
            }
        }

        Role savedRole = roleRepository.save(role);
        return mapper.toRoleResponseDTO(savedRole);
    }

    @Override
    @Transactional
    public void deleteRole(String id) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", id));
        
        // Verificar que el rol no esté siendo usado por usuarios
        long userCount = userRoleRepository.countByRoleId(id);
        if (userCount > 0) {
           throw new IllegalArgumentException("Cannot delete role. It is being used by " + userCount + " user(s).");
        }

        roleRepository.delete(role);
    }

    @Override
    @Transactional
    public RoleResponseDTO addPermissionToRole(String roleId, String permissionId) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));
        com.kraken.models.Permission permission = permissionRepository.findById(permissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", permissionId));

        // Inicializar permissions si es null
        if (role.getPermissions() == null) {
            role.setPermissions(new HashSet<>());
        }

        if (role.getPermissions().contains(permission)) {
           throw new IllegalArgumentException("Role already has this permission");
        }

        role.getPermissions().add(permission);
        Role updatedRole = roleRepository.save(role);
        return mapper.toRoleResponseDTO(updatedRole);
    }

    @Override
    @Transactional
    public RoleResponseDTO removePermissionFromRole(String roleId, String permissionId) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));
        com.kraken.models.Permission permission = permissionRepository.findById(permissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", permissionId));

        // Verificar que permissions no sea null
        if (role.getPermissions() == null || !role.getPermissions().contains(permission)) {
           throw new IllegalArgumentException("Role doesn't have this permission");
        }

        role.getPermissions().remove(permission);
        Role updatedRole = roleRepository.save(role);
        return mapper.toRoleResponseDTO(updatedRole);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Permission> getAllPermissions(Pageable pageable) {
        // Convertir el enum Permission a una lista paginada
        List<Permission> allPermissions = Arrays.asList(Permission.values());
        
        // Validar parámetros de paginación
        int start = Math.max(0, (int) pageable.getOffset());
        int end = Math.min((start + pageable.getPageSize()), allPermissions.size());
        
        // Si start está fuera de rango, devolver página vacía
        if (start >= allPermissions.size()) {
            return new PageImpl<>(Collections.emptyList(), pageable, allPermissions.size());
        }
        
        List<Permission> pageContent = allPermissions.subList(start, end);
        
        return new PageImpl<>(pageContent, pageable, allPermissions.size());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Permission> getRolePermissions(String roleId, Pageable pageable) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

        // Verificar que permissions no sea null
        if (role.getPermissions() == null) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0);
        }

        // Convertir Permission entity a Permission enum
        List<Permission> rolePermissions = role.getPermissions().stream()
                .map(permissionEntity -> {
                    try {
                        return Permission.valueOf(permissionEntity.getCode());
                    } catch (IllegalArgumentException e) {
                        // Log warning pero continúa procesando
                        System.err.println("Warning: Permission code not found in enum: " + permissionEntity.getCode());
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        // Validar parámetros de paginación
        int start = Math.max(0, (int) pageable.getOffset());
        int end = Math.min((start + pageable.getPageSize()), rolePermissions.size());
        
        // Si start está fuera de rango, devolver página vacía
        if (start >= rolePermissions.size()) {
            return new PageImpl<>(Collections.emptyList(), pageable, rolePermissions.size());
        }
        
        List<Permission> pageContent = rolePermissions.subList(start, end);
        
        return new PageImpl<>(pageContent, pageable, rolePermissions.size());
    }
}