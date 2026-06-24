package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.TestStandardTransversalRequestDTO;
import com.kraken.dto.responses.v1.TestStandardTransversalResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.TestStandardTransversalServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
/**
 * Controlador REST para la gestión de estándares transversales de prueba.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener todos los estándares transversales registrados.</li>
 *   <li>Consultar un estándar transversal específico por su ID.</li>
 *   <li>Crear un nuevo estándar transversal a partir de un DTO de solicitud.</li>
 *   <li>Actualizar un estándar transversal existente identificado por su ID.</li>
 *   <li>Eliminar un estándar transversal por su ID.</li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/test-standard-transversals")
@RequiredArgsConstructor
public class TestStandardTransversalController {

    private final TestStandardTransversalServiceInterface service;

    @GetMapping
    @RequirePermission(Permission.STANDARD_TEST_FILTERS_INDEX)
    public ResponseEntity<List<TestStandardTransversalResponseDTO>> getAll() {
        return ResponseEntity.ok(service.getAll());
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.STANDARD_TEST_FILTERS_INDEX)
    public ResponseEntity<TestStandardTransversalResponseDTO> getById(@PathVariable String id) {
        return ResponseEntity.ok(service.getByTestAutomationId(id));
    }

    @PostMapping
    @RequirePermission(Permission.STANDARD_TEST_FILTERS_CREATE)
    public ResponseEntity<TestStandardTransversalResponseDTO> create(@Valid @RequestBody TestStandardTransversalRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.STANDARD_TEST_FILTERS_EDIT)
    public ResponseEntity<TestStandardTransversalResponseDTO> update(@PathVariable String id,
                                                                     @Valid @RequestBody TestStandardTransversalRequestDTO request) {
        return ResponseEntity.ok(service.updateByTestAutomationId(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission(Permission.STANDARD_TEST_FILTERS_DELETE)
    public ResponseEntity<Void> delete(@PathVariable String id) {
        service.deleteByTestAutomationId(id);
        return ResponseEntity.noContent().build();
    }
}
