package com.kraken.controllers.v1;

import com.kraken.dto.requests.v1.AiProviderRequestDTO;
import com.kraken.dto.responses.v1.AiProviderResponseDTO;
import com.kraken.services.v1.AiProviderServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para gestionar proveedores de IA.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener la lista completa de proveedores ({@link #getAll()}).</li>
 *   <li>Consultar un proveedor específico por su ID ({@link #getById(Long)}).</li>
 *   <li>Crear un nuevo proveedor a partir de un {@link AiProviderRequestDTO} ({@link #create(AiProviderRequestDTO)}).</li>
 *   <li>Actualizar un proveedor existente ({@link #update(Long, AiProviderRequestDTO)}).</li>
 *   <li>Eliminar un proveedor por su ID ({@link #delete(Long)}).</li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/ai-providers")
@RequiredArgsConstructor
public class AiProviderController {

    private final AiProviderServiceInterface service;

    @GetMapping
    public ResponseEntity<List<AiProviderResponseDTO>> getAll() {
        return ResponseEntity.ok(service.getAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<AiProviderResponseDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PostMapping
    public ResponseEntity<AiProviderResponseDTO> create(@Valid @RequestBody AiProviderRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AiProviderResponseDTO> update(@PathVariable Long id,
                                                        @Valid @RequestBody AiProviderRequestDTO request) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}

