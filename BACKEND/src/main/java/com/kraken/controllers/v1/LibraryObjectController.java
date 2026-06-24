package com.kraken.controllers.v1;

import com.kraken.annotations.CheckOrganizationActive;
import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.LibraryObjectRequestDTO;
import com.kraken.dto.responses.v1.LibraryObjectResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.LibraryObjectServiceInterface;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Controlador REST para la gestión de objetos de librería.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener todos los objetos, opcionalmente filtrados por <code>viewId</code>.</li>
 *   <li>Consultar un objeto específico por su ID.</li>
 *   <li>Crear un nuevo objeto a partir de un DTO de solicitud.</li>
 *   <li>Actualizar un objeto existente identificado por su ID.</li>
 *   <li>Eliminar un objeto por su ID.</li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/library-objects")
@RequiredArgsConstructor
public class LibraryObjectController {
    private static final Logger logger = LoggerFactory.getLogger(LibraryObjectController.class);
    private final LibraryObjectServiceInterface libraryObjectService;

    @GetMapping
    @CheckOrganizationActive
    @RequirePermission(Permission.OBJECT_LIBRARY_INDEX)
    public ResponseEntity<List<LibraryObjectResponseDTO>> getAllObjects(
            @RequestParam(required = false) String viewId) {
        
        List<LibraryObjectResponseDTO> response = libraryObjectService.getAllObjects(viewId);
        
        // Log de verificación
        response.forEach(dto -> 
            logger.info("RESPONSE - Object ID: {}, View ID: {}, App ID: {}", 
                dto.id(), dto.libraryViewId(), dto.libraryApplicationId())
        );
        
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.OBJECT_LIBRARY_INDEX)
    public ResponseEntity<LibraryObjectResponseDTO> getObjectById(@PathVariable String id) {
        LibraryObjectResponseDTO response = libraryObjectService.getObjectById(id);
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @CheckOrganizationActive
    @RequirePermission(Permission.OBJECT_LIBRARY_CREATE)
    public ResponseEntity<LibraryObjectResponseDTO> createObject(
            @Valid @RequestBody LibraryObjectRequestDTO objectDTO) {
        LibraryObjectResponseDTO response = libraryObjectService.createObject(objectDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    @CheckOrganizationActive
    @RequirePermission(Permission.OBJECT_LIBRARY_EDIT)
    public ResponseEntity<Map<String, Object>> updateObject(
            @PathVariable String id,
            @Valid @RequestBody LibraryObjectRequestDTO objectDTO) {
        LibraryObjectResponseDTO response = libraryObjectService.updateObject(id, objectDTO);
        Map<String, Object> result = new HashMap<>();
        result.put("message", "Objeto actualizado y sincronizado en todos los scripts asociados");
        result.put("object", response);
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    @CheckOrganizationActive
    @RequirePermission(Permission.OBJECT_LIBRARY_DELETE)
    public ResponseEntity<Void> deleteObject(@PathVariable String id) {
        libraryObjectService.deleteObject(id);
        return ResponseEntity.noContent().build();
    }
}