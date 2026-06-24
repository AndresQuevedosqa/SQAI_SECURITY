package com.kraken.controllers.v1;

import com.kraken.dto.responses.v1.UserOrganizationResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.UserOrganizationRequestDTO;
import com.kraken.dto.requests.v1.UserOrganizationSyncRequestDTO;
import com.kraken.services.v1.UserOrganizationServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para la gestión de organizaciones asociadas a un usuario.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener todas las organizaciones asociadas a un usuario.</li>
 *   <li>Añadir una organización a un usuario.</li>
 *   <li>Sincronizar las organizaciones de un usuario con base en un DTO de sincronización.</li>
 *   <li>Eestablecer una organización como predeterminada para un usuario.</li>
 *   <li>Obtener la organización predeterminada de un usuario.</li>
 *   <li>Eliminar una organización asociada a un usuario.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/users/{userId}/organizations")
@RequiredArgsConstructor
public class UserOrganizationController {

    private final UserOrganizationServiceInterface userOrganizationService;

    @GetMapping
    @RequirePermission(Permission.USER_ORGANIZATION_GET)
    public ResponseEntity<List<UserOrganizationResponseDTO>> getUserOrganizations(
            @PathVariable String userId) {
        return ResponseEntity.ok(userOrganizationService.getUserOrganizations(userId));
    }

    @PostMapping
    @RequirePermission(Permission.USER_ORGANIZATION_ASSIGN)
    public ResponseEntity<UserOrganizationResponseDTO> addOrganizationToUser(
            @PathVariable String userId,
            @Valid @RequestBody UserOrganizationRequestDTO request) {
        UserOrganizationResponseDTO response = userOrganizationService.addOrganizationToUser(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/sync")
    @RequirePermission(Permission.USER_ORGANIZATION_SYNC)
    public ResponseEntity<Void> syncUserOrganizations(
            @Valid @RequestBody UserOrganizationSyncRequestDTO syncDTO) {
        userOrganizationService.syncUserOrganizations(syncDTO);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{organizationId}/default")
    @RequirePermission(Permission.USER_ORGANIZATION_SYNC)
    public ResponseEntity<UserOrganizationResponseDTO> setDefaultOrganization(
            @PathVariable String userId,
            @PathVariable String organizationId) {
        return ResponseEntity.ok(userOrganizationService.setDefaultOrganization(userId, organizationId));
    }

    @GetMapping("/default")
    @RequirePermission(Permission.USER_ORGANIZATION_DEFAULT)
    public ResponseEntity<UserOrganizationResponseDTO> getDefaultOrganization(
            @PathVariable String userId) {
        return ResponseEntity.ok(userOrganizationService.getDefaultOrganization(userId));
    }

    @DeleteMapping("/{organizationId}")
    @RequirePermission(Permission.USER_ORGANIZATION_DELETE)
    public ResponseEntity<Void> removeOrganizationFromUser(
            @PathVariable String userId,
            @PathVariable String organizationId) {
        userOrganizationService.removeOrganizationFromUser(userId, organizationId);
        return ResponseEntity.noContent().build();
    }
}