package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.enums.Permission;
import com.kraken.models.LibraryApplication;
import com.kraken.repositories.LibraryApplicationRepository;
import org.springframework.web.bind.annotation.*;
import com.kraken.models.LibraryView;
import com.kraken.repositories.LibraryViewRepository;
import java.util.UUID;

import java.util.List;
import java.util.stream.Collectors;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;

import com.kraken.dto.ApiResponse;

/**
 * Controlador REST para la gestión de aplicaciones de librería.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener todas las aplicaciones registradas.</li>
 *   <li>Consultar aplicaciones activas y no eliminadas de una organización específica.</li>
 *   <li>Crear una nueva aplicación y guardarla en el repositorio.</li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/library-applications")
public class LibraryApplicationController {
    private final LibraryApplicationRepository libraryApplicationRepository;
    private final LibraryViewRepository libraryViewRepository;

    public LibraryApplicationController(LibraryApplicationRepository libraryApplicationRepository, LibraryViewRepository libraryViewRepository) {
        this.libraryApplicationRepository = libraryApplicationRepository;
        this.libraryViewRepository = libraryViewRepository;
    }

    /**
     * Endpoint para guardar múltiples aplicaciones asociadas a una organización.
     * Valida que no existan nombres duplicados para la organización.
     */
    @PostMapping("/bulk")
    @RequirePermission(Permission.LIBRARY_APPLICATION_CREATE)
    public ResponseEntity<ApiResponse<List<LibraryApplication>>> createMultipleApplications(@RequestBody Map<String, Object> payload) {
        String organizationId = (String) payload.get("organizationId");
        List<Map<String, Object>> applications = (List<Map<String, Object>>) payload.get("applications");
        if (organizationId == null || applications == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.<List<LibraryApplication>>builder()
                    .success(false)
                    .message("organizationId y applications son requeridos")
                    .status(HttpStatus.BAD_REQUEST.value())
                    .build());
        }

        List<String> names = applications.stream()
                .map(app -> (String) app.get("name"))
                .collect(Collectors.toList());
        long uniqueCount = names.stream().distinct().count();
        if (uniqueCount != names.size()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.<List<LibraryApplication>>builder()
                    .success(false)
                    .message("No se permiten nombres de aplicación duplicados al crear múltiples aplicaciones")
                    .status(HttpStatus.BAD_REQUEST.value())
                    .build());
        }

        List<LibraryApplication> existingApps = libraryApplicationRepository.findByOrganizationId(organizationId);
        List<String> existingNames = existingApps.stream().map(LibraryApplication::getName).collect(Collectors.toList());
        List<String> duplicated = names.stream().filter(existingNames::contains).collect(Collectors.toList());
        if (!duplicated.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.<List<LibraryApplication>>builder()
                    .success(false)
                    .message("Ya existen aplicaciones con los siguientes nombres para la organización: " + duplicated)
                    .status(HttpStatus.CONFLICT.value())
                    .build());
        }

        List<LibraryApplication> toSave = applications.stream().map(appMap -> {
            LibraryApplication app = new LibraryApplication();
            app.setName((String) appMap.get("name"));
            app.setActive(appMap.get("active") != null ? (Boolean) appMap.get("active") : true);
            app.setOrganizationId(organizationId);
            return app;
        }).collect(Collectors.toList());

        try {
            List<LibraryApplication> saved = libraryApplicationRepository.saveAll(toSave);
            // Crear vistas por defecto para cada aplicación
            List<String> defaultViews = List.of("Home", "Login", "PageOperación1", "PageOperación2");
            for (LibraryApplication app : saved) {
                for (String viewName : defaultViews) {
                    LibraryView view = LibraryView.builder()
                            .id(UUID.randomUUID().toString())
                            .name(viewName)
                            .libraryApplication(app)
                            .build();
                    libraryViewRepository.save(view);
                }
            }
            return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.<List<LibraryApplication>>builder()
                    .success(true)
                    .message("Aplicaciones creadas exitosamente")
                    .data(saved)
                    .status(HttpStatus.CREATED.value())
                    .build());
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.<List<LibraryApplication>>builder()
                    .success(false)
                    .message("Error al guardar las aplicaciones: " + e.getMessage())
                    .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                    .build());
        }
    }

    @GetMapping
    @RequirePermission(Permission.LIBRARY_APPLICATION_INDEX)
    public List<Map<String, Object>> getAllApplications() {
        return libraryApplicationRepository.findAllWithOrganizationName().stream()
            .map(objArr -> {
                LibraryApplication app = (LibraryApplication) objArr[0];
                String organizationName = (String) objArr[1];
                Map<String, Object> map = new java.util.HashMap<>();
                map.put("id", app.getId());
                map.put("name", app.getName());
                map.put("active", app.isActive());
                map.put("organizationId", app.getOrganizationId());
                map.put("createdAt", app.getCreatedAt());
                map.put("updatedAt", app.getUpdatedAt());
                map.put("deletedAt", app.getDeletedAt());
                map.put("organizationName", organizationName);
                return map;
            })
            .collect(Collectors.toList());
    }
    @GetMapping("/organization/{organizationId}")
    @RequirePermission(Permission.LIBRARY_APPLICATION_INDEX)
    public List<LibraryApplication> getAllApplicationsByOrganization(@PathVariable String organizationId) {
        return libraryApplicationRepository.findByOrganizationIdAndActiveTrueAndDeletedAtIsNull(organizationId);
    }
    @PostMapping
    @RequirePermission(Permission.LIBRARY_APPLICATION_CREATE)
    public LibraryApplication createApplication(@RequestBody LibraryApplication libraryApplication) {
        return libraryApplicationRepository.save(libraryApplication);
    }
}