package com.kraken.controllers.v1;

import com.kraken.dto.requests.v1.LibraryViewRequestDTO;
import com.kraken.dto.responses.v1.LibraryViewResponseDTO;
import com.kraken.services.v1.LibraryViewServiceInterface;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

/**
 * Controlador REST para la gestión de vistas de librería.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Crear una nueva vista de librería.</li>
 *   <li>consultar una vista específica por su ID.</li>
 *   <li>Obtener todas las vistas registradas.</li>
 *   <li>Actualizar una vista existente.</li>
 *   <li>Eliminar una vista por su ID.</li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/library-views")
@RequiredArgsConstructor
public class LibraryViewController {
    private final LibraryViewServiceInterface libraryViewService;

    @PostMapping
    public ResponseEntity<LibraryViewResponseDTO> createView(
            @Valid @RequestBody LibraryViewRequestDTO viewDTO) {
        LibraryViewResponseDTO createdView = libraryViewService.createView(viewDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdView);
    }

    @GetMapping("/{id}")
    public ResponseEntity<LibraryViewResponseDTO> getViewById(@PathVariable String id) {
        LibraryViewResponseDTO view = libraryViewService.getViewById(id);
        return ResponseEntity.ok(view);
    }

    @GetMapping
    public ResponseEntity<List<LibraryViewResponseDTO>> getAllViews() {
        List<LibraryViewResponseDTO> response = libraryViewService.getAllViews();
        
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<LibraryViewResponseDTO> updateView(
            @PathVariable String id,
            @Valid @RequestBody LibraryViewRequestDTO viewDTO) {
        LibraryViewResponseDTO updatedView = libraryViewService.updateView(id, viewDTO);
        return ResponseEntity.ok(updatedView);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteView(@PathVariable String id) {
        libraryViewService.deleteView(id);
        return ResponseEntity.noContent().build();
    }
}