package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.LibraryViewRequestDTO;
import com.kraken.dto.requests.v1.OrganizationRequestDTO;
import com.kraken.dto.responses.v1.LibraryViewResponseDTO;
import com.kraken.dto.responses.v1.OrganizationResponseDTO;
import com.kraken.dto.responses.v1.PromptResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.models.LibraryApplication;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.services.v1.LibraryViewServiceInterface;
import com.kraken.services.v1.OrganizationServiceInterface;
import com.kraken.services.v1.TestCaseService;
import com.kraken.utilities.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.apache.coyote.Response;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.kraken.dto.ApiResponse;
import com.kraken.dto.ApiResponseUtil;
import com.kraken.exceptions.ConflictException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controlador REST para la gestión de organizaciones.
 * Expone endpoints que permiten:
 * <ul>
 *   <Obtener todas las organizaciones registradas.</li>
 *   <Consultar una organización específica por su ID.</li>
 *   <Consultar una organización por su slug único.</li>
 *   <Crear una nueva organización a partir de un DTO de solicitud.</li>
 *   <Actualizar una organización existente identificada por su ID.</li>
 *   <Eliminar una organización por su ID.</li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/organizations")
@RequiredArgsConstructor
public class OrganizationController {

    private final OrganizationServiceInterface organizationService;
    private final TestCaseService testCaseService;
    private final SecurityUtils securityUtils;
    private final LibraryApplicationRepository libraryApplicationRepository;
    private final LibraryViewServiceInterface libraryViewService;

    @GetMapping
    @RequirePermission(Permission.ORGANIZATIONS_INDEX)
    public ResponseEntity<List<OrganizationResponseDTO>> getAllOrganizations() {
        return ResponseEntity.ok(organizationService.getAllOrganizations());
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.ORGANIZATIONS_INDEX)
    public ResponseEntity<OrganizationResponseDTO> getOrganizationById(@PathVariable String id) {
        return ResponseEntity.ok(organizationService.getOrganizationById(id));
    }

    @GetMapping("/slug/{slug}")
    @RequirePermission(Permission.ORGANIZATIONS_EDIT_SLUG)
    public ResponseEntity<OrganizationResponseDTO> getOrganizationBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(organizationService.getOrganizationBySlug(slug));
    }

    @PostMapping
    @RequirePermission(Permission.ORGANIZATIONS_CREATE)
    public ResponseEntity<OrganizationResponseDTO> createOrganization(
            @Valid @RequestBody OrganizationRequestDTO organizationDTO) {
        OrganizationResponseDTO response = organizationService.createOrganization(organizationDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.ORGANIZATIONS_EDIT)
    public ResponseEntity<OrganizationResponseDTO> updateOrganization(
            @PathVariable String id,
            @Valid @RequestBody OrganizationRequestDTO organizationDTO) {
        return ResponseEntity.ok(organizationService.updateOrganization(id, organizationDTO));
    }

    @DeleteMapping("/{id}")
    @RequirePermission(Permission.ORGANIZATIONS_DELETE)
    public ResponseEntity<Void> deleteOrganization(@PathVariable String id) {
        organizationService.deleteOrganization(id);
        return ResponseEntity.noContent().build();
    }

    //Endpoints para edición organización
    @PutMapping("/{id}/general")
    @RequirePermission(Permission.ORGANIZATIONS_EDIT)
    public ResponseEntity<ApiResponse<OrganizationResponseDTO>> updateOrganizationGeneralInfo(
                @PathVariable String id,
                @Valid @RequestBody Map<String, Object> body) {
            try {
                // Extraer los campos esperados
                String name = (String) body.get("name");
                String slug = (String) body.get("slug");
                String description = (String) body.get("description");

                // Construir el DTO original y setear description si corresponde
                OrganizationRequestDTO.OrganizationRequestDTOBuilder dtoBuilder = OrganizationRequestDTO.builder();
                if (name != null) dtoBuilder.name(name);
                if (slug != null) dtoBuilder.slug(slug);
                if (description != null) dtoBuilder.description(description);
                // Si hay más campos en OrganizationRequestDTO, agregarlos aquí si es necesario
                OrganizationRequestDTO dto = dtoBuilder.build();

                OrganizationResponseDTO updated = organizationService.updateGeneralInfo(id, dto);
                return ResponseEntity.status(HttpStatus.OK)
                    .body(ApiResponse.<OrganizationResponseDTO>builder()
                        .success(true)
                        .message(ApiResponseUtil.getMensajeGlobal(HttpStatus.OK.value(), "organization"))
                        .data(updated)
                        .status(HttpStatus.OK.value())
                        .build());
            } catch (ConflictException e) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.<OrganizationResponseDTO>builder()
                        .success(false)
                        .message(e.getMessage())
                        .status(HttpStatus.CONFLICT.value())
                        .errors(List.of(Map.of(
                            "field", "general",
                            "message", e.getMessage())))
                        .build());
            } catch (Exception e) {
                String errorMsg = e.getMessage() != null ? e.getMessage() : "Error al actualizar organización";
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.<OrganizationResponseDTO>builder()
                        .success(false)
                        .message(ApiResponseUtil.getMensajeGlobal(HttpStatus.BAD_REQUEST.value(), "organization"))
                        .status(HttpStatus.BAD_REQUEST.value())
                        .errors(List.of(Map.of(
                            "field", "general",
                            "message", errorMsg)))
                        .build());
            }
            }

    //Estado de la organización
    @PutMapping("/{id}/status")
    @RequirePermission(Permission.ORGANIZATIONS_ACTIVE_INACTIVE)
    public ResponseEntity<ApiResponse<OrganizationResponseDTO>> updateStatus(
            @PathVariable String id,
            @RequestBody Map<String, Boolean> body) {
        try {
            boolean active = body.get("active");
            OrganizationResponseDTO updated = organizationService.updateStatus(id, active);
            return ResponseEntity.status(HttpStatus.OK)
                    .body(ApiResponse.<OrganizationResponseDTO>builder()
                            .success(true)
                            .message(active
                                    ? "La organización ha sido activada exitosamente"
                                    : "La organización fue inactivada correctamente")
                            .data(updated)
                            .status(HttpStatus.OK.value())
                            .build());
        } catch (Exception e) {
            String errorMsg = e.getMessage() != null ? e.getMessage() : "Error al actualizar estado";
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.<OrganizationResponseDTO>builder()
                            .success(false)
                            .message(ApiResponseUtil.getMensajeGlobal(HttpStatus.BAD_REQUEST.value(), "organization"))
                            .status(HttpStatus.BAD_REQUEST.value())
                            .errors(List.of(Map.of(
                                    "field", "status",
                                    "message", errorMsg)))
                            .build());
        }
    }

    //Recursos deshabilitados de la organización
    @GetMapping("/{id}/disabled-resources")
    @RequirePermission(Permission.ORGANIZATIONS_EDIT)
    public ResponseEntity<List<String>> getDisabledResources(@PathVariable String id) {
        List<String> disabledResources = organizationService.getDisabledResources(id);
        return ResponseEntity.ok(disabledResources);
    }

    //Logs de modificación
    @GetMapping("/{id}/logs")
    @RequirePermission(Permission.ORGANIZATIONS_INDEX)
    public ResponseEntity<List<String>> getLogs(@PathVariable String id ){
        return ResponseEntity.ok(organizationService.getOrganizationLogs(id));
    }


    @PostMapping("/create-with-apps-and-views")  
    @RequirePermission(Permission.ORGANIZATIONS_CREATE)
    public ResponseEntity<?> createOrganizationWithAppsAndViewsV2(
            @Valid @RequestBody com.kraken.dto.requests.v1.OrganizationWithAppsRequestDTO orgWithAppsDTO) {

        try {
            // Crear la organización
            OrganizationResponseDTO orgResponse = organizationService.createOrganization(orgWithAppsDTO.getOrganization());
            String orgId = orgResponse.getId();

            // Crear las aplicaciones
            List<LibraryApplication> createdApps = orgWithAppsDTO.getApplications().stream()
                    .map(appDTO -> LibraryApplication.builder()
                            .name(appDTO.getName())
                            .organizationId(orgId)
                            .active(appDTO.getActive() != null ? appDTO.getActive() : true)
                            .build())
                    .map(libraryApplicationRepository::save)
                    .toList();

            // Crear las vistas por defecto para cada aplicación
            List<String> defaultViews = List.of("Home", "Login", "PageOperación1", "PageOperación2");
            Map<String, List<LibraryViewResponseDTO>> viewsByApp = new HashMap<>();

            for (LibraryApplication app : createdApps) {
                List<LibraryViewResponseDTO> createdViews = defaultViews.stream()
                    .map(viewName -> {
                        LibraryViewRequestDTO viewDTO = new LibraryViewRequestDTO(viewName, app.getId());
                        return libraryViewService.createView(viewDTO);
                    })
                    .toList();
                viewsByApp.put(app.getName(), createdViews);
            }

            Map<String, Object> data = new HashMap<>();
            data.put("organization", orgResponse);
            data.put("applications", createdApps);
            data.put("defaultViewsByApplication", viewsByApp);

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.<Map<String, Object>>builder()
                            .success(true)
                            .message(ApiResponseUtil.getMensajeGlobal(HttpStatus.CREATED.value(), "organization"))
                            .data(data)
                            .status(HttpStatus.CREATED.value())
                            .build());
        } catch (Exception e) {
            String errorMsg = e.getMessage() != null ? e.getMessage() : "Error al crear organización con aplicaciones";
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.<Map<String, Object>>builder()
                            .success(false)
                            .message("Error al crear la organización")
                            .status(HttpStatus.BAD_REQUEST.value())
                            .errors(List.of(Map.of(
                                    "field", "organization",
                                    "message", errorMsg)))
                            .build());
        }
    }
}