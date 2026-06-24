package com.kraken.controllers.v1;

import com.kraken.dto.requests.v1.UserProfileRequestDTO;
import com.kraken.dto.responses.v1.UserProfileResponseDTO;
import com.kraken.services.v1.UserProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controlador REST para la gestión del perfil de usuario.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener el perfil del usuario actualmente autenticado.</li>
 *   <li>Actualizar el perfil existente del usuario o crear uno nuevo si aún no existe.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/profile")
@RequiredArgsConstructor
public class UserProfileController {

    private final UserProfileService userProfileService;

    @GetMapping
    public ResponseEntity<UserProfileResponseDTO> getCurrentUserProfile() {
        return ResponseEntity.ok(userProfileService.getCurrentUserProfile());
    }

    @PutMapping
    public ResponseEntity<UserProfileResponseDTO> updateOrCreateProfile(
            @Valid @RequestBody UserProfileRequestDTO request) {
        return ResponseEntity.ok(userProfileService.updateOrCreateProfile(request));
    }
}