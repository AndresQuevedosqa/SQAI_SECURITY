package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.TestTypeRequestDTO;
import com.kraken.dto.responses.v1.TestTypeResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.TestTypeServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para la gestión de tipos de prueba.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener todos los tipos de prueba registrados.</li>
 *   <li>Consultar un tipo de prueba específico por su ID.</li>
 *   <li>Crear un nuevo tipo de prueba a partir de un DTO de solicitud.</li>
 *   <li>Actualizar un tipo de prueba existente identificado por su ID.</li>
 *   <li>Eliminar un tipo de prueba por su ID.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/test-types")
@RequiredArgsConstructor
public class TestTypeController {

    private final TestTypeServiceInterface service;

    @GetMapping
    @RequirePermission(Permission.TEST_TYPE_FILTERS_INDEX)
    public ResponseEntity<List<TestTypeResponseDTO>> getAll() {
        return ResponseEntity.ok(service.getAll());
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.TEST_TYPE_FILTERS_INDEX)
    public ResponseEntity<TestTypeResponseDTO> getById(@PathVariable String id) {
        return ResponseEntity.ok(service.getByTestAutomationId(id));
    }

    @PostMapping
    @RequirePermission(Permission.TEST_TYPE_FILTERS_CREATE)
    public ResponseEntity<TestTypeResponseDTO> create(@Valid @RequestBody TestTypeRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.TEST_TYPE_FILTERS_EDIT)
    public ResponseEntity<TestTypeResponseDTO> update(@PathVariable String id, @Valid @RequestBody TestTypeRequestDTO request) {
        return ResponseEntity.ok(service.updateByTestAutomationId(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission(Permission.TEST_TYPE_FILTERS_DELETE)
    public ResponseEntity<Void> delete(@PathVariable String id) {
        service.deleteByTestAutomationId(id);
        return ResponseEntity.noContent().build();
    }
}
