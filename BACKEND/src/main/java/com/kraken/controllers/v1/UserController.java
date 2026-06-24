package com.kraken.controllers.v1;

import com.kraken.annotations.CheckOrganizationActive;
import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.ChangePasswordRequestDTO;
import com.kraken.dto.requests.v1.UserRequestDTO;
import com.kraken.dto.requests.v1.UserUpdateRequestDTO;
import com.kraken.dto.responses.v1.UserOrganizationResponseDTO;
import com.kraken.dto.responses.v1.UserResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.dto.responses.v1.UserProfileResponseDTO;
import com.kraken.services.v1.*;
import com.kraken.dto.responses.v1.UserMonitoringResponseDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.Arrays;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserOrganizationServiceInterface userOrganizationService;
    private final UserProfileService userProfileService;
    private final UserServiceInterface userService;
    private final PasswordService passwordService;
    private final UserMonitoringServiceInterface userMonitoringService;

    //@PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @CheckOrganizationActive 
    @RequirePermission(Permission.USERS_CREATE)
    public ResponseEntity<Object> createUser(@RequestBody UserRequestDTO userDTO) {
        // Validación manual de rol ADMIN
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        // if (!isAdmin) {
        //     return ResponseEntity.status(HttpStatus.FORBIDDEN)
        //         .body(Map.of(
        //             "success", false,
        //             "error", "Access denied",
        //             "message", "No tienes permisos para realizar esta acción. Se requiere rol de Administrador."
        //         ));
        // }
        try {
            UserResponseDTO createdUser = userService.createUser(userDTO);
            return ResponseEntity.status(HttpStatus.CREATED).body(createdUser);
        } catch (IllegalArgumentException e) {
            // ...existing code...
            Map<String, Object> errorResponse = Map.of(
                "success", false,
                "message", "Error al crear usuario",
                "errors", List.of(
                            Map.of(
                                    "field", determineErrorField(e.getMessage()),
                                    "message", e.getMessage()
                            )
                    )
            );
            return ResponseEntity.badRequest().body(errorResponse);
        } catch (Exception e) {
            // ...existing code...
            Map<String, Object> errorResponse = Map.of(
                "success", false,
                "message", "Error interno del servidor",
                "errors", List.of(
                            Map.of(
                                    "field", "general",
                                    "message", e.getMessage()
                            )
                    )
            );
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    private String determineErrorField(String errorMessage) {
        if (errorMessage == null) return "general";
        
        String lowerMessage = errorMessage.toLowerCase();
        if (lowerMessage.contains("email") || lowerMessage.contains("correo")) {
            return "email";
        } else if (lowerMessage.contains("username") || lowerMessage.contains("usuario")) {
            return "username";
        } else if (lowerMessage.contains("password") || lowerMessage.contains("contraseña")) {
            return "password";
        }
        return "general";
    }

    @PostMapping("/change-password")
    @RequirePermission(Permission.PROFILE_CHANGE_PASSWORD)
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequestDTO request) {
        passwordService.changePassword(request);
        return ResponseEntity.ok().build();
    }
    
    @GetMapping("/{id}")
    @RequirePermission(Permission.USERS_INDEX)
    public ResponseEntity<UserResponseDTO> getUserById(@PathVariable String id) {
        UserResponseDTO user = userService.getUserById(id);
        return ResponseEntity.ok(user);
    }

    @GetMapping
    @CheckOrganizationActive 
    @RequirePermission(Permission.USERS_INDEX)
    public ResponseEntity<List<UserResponseDTO>> getAllUsers(
            @RequestParam(required = false) String word,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String roleId) {
        List<UserResponseDTO> users = userService.getAllUsers(word, active, roleId);
        return ResponseEntity.ok(users);
    }

    //@PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    @CheckOrganizationActive 
    @RequirePermission(Permission.USERS_EDIT)
    public ResponseEntity<Object> updateUser(
            @PathVariable String id, 
            @Valid @RequestBody UserRequestDTO userDTO) {
        // Validación manual de rol ADMIN
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        // if (!isAdmin) {
        //     return ResponseEntity.status(HttpStatus.FORBIDDEN)
        //         .body(Map.of(
        //             "success", false,
        //             "error", "Access denied",
        //             "message", "No tienes permisos para realizar esta acción. Se requiere rol de Administrador."
        //         ));
        // }
        UserResponseDTO updatedUser = userService.updateUser(id, userDTO);
        return ResponseEntity.ok(updatedUser);
    }

    @GetMapping("/organizations")
    //@RequirePermission(Permission.USER_ORGANIZATION_GET)
    public ResponseEntity<List<UserOrganizationResponseDTO>> getOrganizationsByDefaultuser() {
        return ResponseEntity.ok(userOrganizationService.getOrganizationsByDefaultuser());
    }

    @PatchMapping("/organization/{organizationId}/default")
    //@RequirePermission(Permission.USER_ORGANIZATION_ASSIGN)
    public ResponseEntity<UserOrganizationResponseDTO> setDefaultOrganizationToUser(@PathVariable String organizationId) {
        return ResponseEntity.ok(userOrganizationService.setDefaultOrganizationToUser(organizationId));
    }
    
    @PatchMapping("/application/{libraryApplicationId}/default")
    //@RequirePermission(Permission.USER_APPLICATION_DEFAULT)
    public ResponseEntity<UserProfileResponseDTO> setDefaultApplicationToUser(@PathVariable String libraryApplicationId) {
        return ResponseEntity.ok(userProfileService.setDefaultApplicationToUser(libraryApplicationId));
    }
    
    @PatchMapping("/{userId}") // Usar PATCH para actualizaciones parciales
    public ResponseEntity<UserResponseDTO> partialUpdateUser(
            @PathVariable("userId") String id,
            @Valid @RequestBody UserUpdateRequestDTO updateDTO) {
        return ResponseEntity.ok(userService.updatePatchUser(id, updateDTO));
    }

    //@PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{userId}")
    @CheckOrganizationActive
    @RequirePermission(Permission.USERS_DELETE)
    public ResponseEntity<Object> deleteUser(@PathVariable("userId") String id) {
        // Validación manual de rol ADMIN
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        // if (!isAdmin) {
        //     return ResponseEntity.status(HttpStatus.FORBIDDEN)
        //         .body(Map.of(
        //             "success", false,
        //             "error", "Access denied",
        //             "message", "No tienes permisos para realizar esta acción. Se requiere rol de Administrador."
        //         ));
        // }
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    //@PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{userId}/roles/{roleId}")
    @RequirePermission(Permission.USER_ROLE_ASSIGN)
    public ResponseEntity<Object> addRoleToUser(
            @PathVariable("userId") String userId, 
            @PathVariable String roleId) {
        // Validación manual de rol ADMIN
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        // if (!isAdmin) {
        //     return ResponseEntity.status(HttpStatus.FORBIDDEN)
        //         .body(Map.of(
        //             "success", false,
        //             "error", "Access denied",
        //             "message", "No tienes permisos para realizar esta acción. Se requiere rol de Administrador."
        //         ));
        // }
        UserResponseDTO user = userService.addRoleToUser(userId, roleId);
        return ResponseEntity.ok(user);
    }

    //@PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{userId}/roles/{roleId}")
    @RequirePermission(Permission.USER_ROLE_REMOVE)
    public ResponseEntity<Object> removeRoleFromUser(
            @PathVariable String userId, 
            @PathVariable String roleId) {
        // Validación manual de rol ADMIN
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        // if (!isAdmin) {
        //     return ResponseEntity.status(HttpStatus.FORBIDDEN)
        //         .body(Map.of(
        //             "success", false,
        //             "error", "Access denied",
        //             "message", "No tienes permisos para realizar esta acción. Se requiere rol de Administrador."
        //         ));
        // }
        UserResponseDTO user = userService.removeRoleFromUser(userId, roleId);
        return ResponseEntity.ok(user);
    }

    //Nuevo EndPoint, para estadísticas de usuarios
    @GetMapping("/stats")
    public ResponseEntity<UserMonitoringResponseDTO> getUserStats(){
        UserMonitoringResponseDTO stats = userMonitoringService.getUserStats();
        return ResponseEntity.ok(stats);
    }
    //Validación explícita de permisos
    //@PreAuthorize("hasRole('ADMIN')") // Permitir acceso a usuarios autenticados
    @PutMapping("/users/{id}")
    public ResponseEntity<UserResponseDTO> updateUserById(
            @PathVariable String id,
            @Valid @RequestBody UserUpdateRequestDTO userUpdateRequestDTO) {
        UserResponseDTO updatedUser = userService.updatePatchUser(id, userUpdateRequestDTO);
        return ResponseEntity.ok(updatedUser);
    }
}