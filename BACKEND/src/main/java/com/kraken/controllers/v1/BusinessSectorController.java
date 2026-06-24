package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.BusinessSectorRequestDTO;
import com.kraken.dto.responses.v1.BusinessSectorResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.BusinessSectorServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para la gestión de sectores de negocio.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener todos los sectores registrados ({@link #getAll()}).</li>
 *   <li>Consultar un sector específico por su ID ({@link #getById(Long)}).</li>
 *   <li>Crear un nuevo sector a partir de un {@link BusinessSectorRequestDTO} ({@link #create(BusinessSectorRequestDTO)}).</li>
 *   <li>Actualizar un sector existente ({@link #update(Long, BusinessSectorRequestDTO)}).</li>
 *   <li>Eliminar un sector por su ID ({@link #delete(Long)}).</li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/business-sectors")
@RequiredArgsConstructor
public class BusinessSectorController {

    private final BusinessSectorServiceInterface service;

    @GetMapping
    @RequirePermission(Permission.ECONOMIC_SECTOR_FILTERS_INDEX)
    public ResponseEntity<List<BusinessSectorResponseDTO>> getAll(
            @RequestParam(value = "serviceId", required = false) Long serviceId) {
        return ResponseEntity.ok(service.getAll(serviceId));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.ECONOMIC_SECTOR_FILTERS_INDEX)
    public ResponseEntity<BusinessSectorResponseDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PostMapping
    @RequirePermission(Permission.ECONOMIC_SECTOR_FILTERS_CREATE)
    public ResponseEntity<BusinessSectorResponseDTO> create(@Valid @RequestBody BusinessSectorRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.ECONOMIC_SECTOR_FILTERS_EDIT)
    public ResponseEntity<BusinessSectorResponseDTO> update(@PathVariable Long id, @Valid @RequestBody BusinessSectorRequestDTO request) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission(Permission.ECONOMIC_SECTOR_FILTERS_DELETE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{businessSectorId}/servicios-dropdown")
    @RequirePermission(Permission.SERVICE_FILTERS_INDEX)
    public ResponseEntity<java.util.List<com.kraken.dto.responses.v1.ServiceDropdownDTO>> getServicesByBusinessSector(
            @PathVariable Long businessSectorId) {
        return ResponseEntity.ok(service.getServicesByBusinessSectorId(businessSectorId));
    }
}
