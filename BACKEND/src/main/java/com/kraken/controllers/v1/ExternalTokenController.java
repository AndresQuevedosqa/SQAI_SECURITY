package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.ExternalTokenRequestDTO;
import com.kraken.dto.responses.v1.ExternalTokenResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.ExternalTokenServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para la gestión de tokens externos.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener todos los tokens registrados</li>
 *   <li>Consultar un token específico por su ID</li>
 *   <li>Crear un nuevo token externo a partir de un {@link}</li>
 *   <li>Actualizar un token existente.</li>
 *   <li>Eliminar un token por su ID </li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/external-tokens")
@RequiredArgsConstructor
public class ExternalTokenController {

    private final ExternalTokenServiceInterface service;

    @GetMapping
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<List<ExternalTokenResponseDTO>> getAll() {
        return ResponseEntity.ok(service.getAll());
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<ExternalTokenResponseDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PostMapping
    public ResponseEntity<ExternalTokenResponseDTO> create(@Valid @RequestBody ExternalTokenRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ExternalTokenResponseDTO> update(@PathVariable Long id, @Valid @RequestBody ExternalTokenRequestDTO request) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}

