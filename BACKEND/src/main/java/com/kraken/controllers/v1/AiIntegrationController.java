package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.AiIntegrationRequestDTO;
import com.kraken.dto.responses.v1.AiIntegrationResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.AiIntegrationServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para gestionar integraciones de IA.
 * <p>
 * Expone endpoints que permiten
 * <ul>
 *   <li>Obtener todas las integraciones disponibles ({@link #getAll()}).</li>
 *   <li>Consultar una integración específica por su ID ({@link #getById(Long)}).</li>
 *   <li>Crear una nueva integración a partir de un {@link AiIntegrationRequestDTO} ({@link #create(AiIntegrationRequestDTO)}).</li>
 *   <li>Actualizar una integración existente ({@link #update(Long, AiIntegrationRequestDTO)}).</li>
 *   <li>Eliminar una integración por su ID ({@link #delete(Long)}).</li>
 * </ul>
 */


@RestController
@RequestMapping("/api/v1/ai-integrations")
@RequiredArgsConstructor
public class AiIntegrationController {

    private final AiIntegrationServiceInterface service;

    @GetMapping
    @RequirePermission(Permission.AI_PROVIDERS_INDEX)
    public ResponseEntity<List<AiIntegrationResponseDTO>> getAll() {
        return ResponseEntity.ok(service.getAll());
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.AI_PROVIDERS_INDEX)
    public ResponseEntity<AiIntegrationResponseDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PostMapping
    @RequirePermission(Permission.AI_PROVIDERS_CREATE)
    public ResponseEntity<AiIntegrationResponseDTO> create(@Valid @RequestBody AiIntegrationRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.AI_PROVIDERS_EDIT)
    public ResponseEntity<AiIntegrationResponseDTO> update(@PathVariable Long id,
                                                           @Valid @RequestBody AiIntegrationRequestDTO request) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}

