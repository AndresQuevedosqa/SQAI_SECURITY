package com.kraken.utilities;

import com.kraken.dto.requests.v1.*;
import com.kraken.dto.responses.v1.*;
import com.kraken.models.*;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Mapper para convertir entre Entidades y DTOs
 */
@Component
public class DTOMapper {

    /**
     * Convierte UserRequestDTO a User (entidad)
     */
    public User toUser(UserRequestDTO userDTO) {
        return User.builder()
                .username(userDTO.getUsername())
                .email(userDTO.getEmail())
                .active(true)
                .accountVerified(false)
                .build();
    }

    /**
     * Convierte User (entidad) a UserResponseDTO
     */
    public UserResponseDTO toUserResponseDTO(User user) {
        return UserResponseDTO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .accountVerified(user.isAccountVerified())
                .active(user.isActive())
                .createdAt(user.getCreatedAt())
                .roles(user.getRoles().stream()
                        .map(Role::getName)
                        .collect(Collectors.toSet()))
                .profile(user.getProfile() != null ? 
                        toUserProfileDTO(user.getProfile()) : null)
                .organizations(user.getOrganizations() != null ?
                        user.getOrganizations().stream()
                                .filter(org -> org.getDeletedAt() == null) // Solo organizaciones activas
                                .map(userOrg -> userOrg.getOrganization().getName())
                                .collect(Collectors.toList()) : List.of())
                .build();
    }

    /**
     * Convierte UserProfile (entidad) a UserProfileDTO
     * Nota: profilePictureUrl se envía como null para optimizar performance
     */
    public UserResponseDTO.UserProfileDTO toUserProfileDTO(UserProfile profile) {
        return UserResponseDTO.UserProfileDTO.builder()
                .firstName(profile.getFirstName())
                .lastName(profile.getLastName())
                .profilePictureUrl(null)
                .build();
    }

    /**
     * Convierte RoleDTO a Role (entidad)
     */
    public Role toRole(RoleRequestDTO roleDTO) {
        return Role.builder()
                .name(roleDTO.getName())
                .description(roleDTO.getDescription())
                .build();
    }

    /**
     * Convierte Role (entidad) a RoleResponseDTO - CORREGIDO
     */
    public RoleResponseDTO toRoleResponseDTO(Role role) {
        // ✅ Cambiar de Set<String> a List<PermissionResponseDTO>
        List<PermissionResponseDTO> permissions = role.getPermissions() != null ? 
                role.getPermissions().stream()
                        .map(this::toPermissionResponseDTO) // ✅ Usar el método de conversión completo
                        .collect(Collectors.toList()) :  // ✅ Cambiar a toList()
                List.of(); // ✅ Cambiar a List.of()

        return RoleResponseDTO.builder()
                .id(role.getId())
                .name(role.getName())
                .description(role.getDescription())
                .createdAt(role.getCreatedAt())
                .updatedAt(role.getUpdatedAt()) // ✅ Agregar updatedAt si existe
                .permissionCount(role.getPermissions() != null ? role.getPermissions().size() : 0) // ✅ Agregar count
                .permissions(permissions) // ✅ Ahora es List<PermissionResponseDTO>
                .build();
    }

    /**
     * Actualiza un User existente con datos de UserRequestDTO
     */
    public void updateUserFromDTO(UserRequestDTO userDTO, User user) {
        if (userDTO.getUsername() != null) {
            user.setUsername(userDTO.getUsername());
        }
        if (userDTO.getEmail() != null) {
            user.setEmail(userDTO.getEmail());
        }
        // Actualizar perfil si existe
        if (user.getProfile() != null) {
            updateUserProfileFromDTO(userDTO, user.getProfile());
        }
    }

    /**
     * Actualiza un UserProfile existente con datos de UserRequestDTO
     */
    public void updateUserProfileFromDTO(UserRequestDTO userDTO, UserProfile profile) {
        // if (userDTO.getFirstName() != null) {
        //     profile.setFirstName(userDTO.getFirstName());
        // }
        // if (userDTO.getLastName() != null) {
        //     profile.setLastName(userDTO.getLastName());
        // }
    }

    /**
     * Convierte PermissionRequestDTO a Permission (entidad)
     */
    public Permission toPermission(PermissionRequestDTO permissionDTO) {
        return Permission.builder()
                .code(permissionDTO.getCode())
                .name(permissionDTO.getName())
                .description(permissionDTO.getDescription())
                .build();
    }

    /**
     * Convierte Permission (entidad) a PermissionResponseDTO - MEJORADO
     */
    public PermissionResponseDTO toPermissionResponseDTO(Permission permission) {
        // Intentar obtener información adicional del enum si existe
        String module = "OTHER";
        boolean isReadOnly = false;
        boolean isWritePermission = false;
        
        try {
            com.kraken.enums.Permission enumPermission = com.kraken.enums.Permission.valueOf(permission.getCode());
            module = enumPermission.getModule();
            isReadOnly = enumPermission.isReadOnly();
            isWritePermission = enumPermission.isWritePermission();
        } catch (IllegalArgumentException e) {
            // Permission code not found in enum, use defaults
        }

        return PermissionResponseDTO.builder()
                .id(permission.getId())
                .code(permission.getCode())
                .name(permission.getName())
                .description(permission.getDescription())
                .module(module) // ✅ Agregar module
                .isReadOnly(isReadOnly) // ✅ Agregar isReadOnly
                .isWritePermission(isWritePermission) // ✅ Agregar isWritePermission
                .createdAt(permission.getCreatedAt())
                .build();
    }

    /**
     * Actualiza un Permission existente con datos de PermissionRequestDTO
     */
    public void updatePermissionFromDTO(PermissionRequestDTO permissionDTO, Permission permission) {
        if (permissionDTO.getCode() != null) {
            permission.setCode(permissionDTO.getCode());
        }
        if (permissionDTO.getName() != null) {
            permission.setName(permissionDTO.getName());
        }
        if (permissionDTO.getDescription() != null) {
            permission.setDescription(permissionDTO.getDescription());
        }
    }
}