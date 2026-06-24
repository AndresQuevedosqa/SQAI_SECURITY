package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.ServiceRequestDTO;
import com.kraken.dto.responses.v1.ServiceResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.ServiceCatalogServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para la gestión de servicios dentro del catálogo.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener todos los servicios, con opción de filtrar por sector de negocio.</li>
 *   <li>Consultar un servicio específico por su ID.</li>
 *   <li>Crear un nuevo servicio a partir de un DTO de solicitud.</li>
 *   <li>Actualizar un servicio existente identificado por su ID.</li>
 *   <li>Eliminar un servicio por su ID.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/services")
@RequiredArgsConstructor
public class ServiceController {

    private final ServiceCatalogServiceInterface service;

    @GetMapping
    @RequirePermission(Permission.SERVICE_FILTERS_INDEX)
    public ResponseEntity<List<ServiceResponseDTO>> getAll(@RequestParam(value = "businessSectorId", required = false) Long businessSectorId) {
        return ResponseEntity.ok(service.getAll(businessSectorId));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.SERVICE_FILTERS_INDEX)
    public ResponseEntity<ServiceResponseDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PostMapping
    @RequirePermission(Permission.SERVICE_FILTERS_CREATE)
    public ResponseEntity<ServiceResponseDTO> create(@Valid @RequestBody ServiceRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.SERVICE_FILTERS_EDIT)
    public ResponseEntity<ServiceResponseDTO> update(@PathVariable Long id,
                                                     @Valid @RequestBody ServiceRequestDTO request) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission(Permission.SERVICE_FILTERS_DELETE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
