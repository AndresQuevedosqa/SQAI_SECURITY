package com.kraken.controllers.v1;

import com.kraken.annotations.CheckOrganizationActive;
import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.TestCaseRecommendRequestDTO;
import com.kraken.dto.requests.v1.TestCaseRequestDTO;
import com.kraken.dto.responses.v1.TestCaseResponseDTO;
import com.kraken.dto.ApiResponse;
import com.kraken.dto.ApiResponseUtil;
import com.kraken.enums.Permission;
import com.kraken.services.v1.TestCaseServiceInterface;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.Data;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.kraken.repositories.TestCaseRequestRepository;

import java.util.List;
import java.util.Map;
/**
 * Controlador REST para la gestión de casos de prueba.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener casos de prueba con filtros opcionales por sector de negocio, tipo de prueba, servicio, estándar transversal y palabra clave.</li>
 *   <li>Listar todos los casos de prueba sin filtros.</li>
 *   <li>Consultar un caso de prueba específico por su ID.</li>
 *   <li>Crear un nuevo caso de prueba.</li>
 *   <li>Actualizar un caso de prueba existente.</li>
 *   <li>Eliminar un caso de prueba por su ID.</li>
 *   <li>Aprobar un caso de prueba.</li>
 *   <li>Desaprobar un caso de prueba.</li>
 *   <li>Recomendar casos de prueba basados en un requestId e índice.</li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/test-cases")
@RequiredArgsConstructor
public class TestCaseController {

    private final TestCaseServiceInterface service;
    private final com.kraken.repositories.UserRepository userRepository;
    private final com.kraken.repositories.TestCaseRepository testCaseRepository;
    private final TestCaseRequestRepository testCaseRequestRepository;

    /**
     * DTO simple para recibir la razón de descarte
     */
    @Data
    public static class DiscardReasonDTO {
        @NotBlank(message = "Reason is required")
        private String reason;
    }

    @GetMapping
    @RequirePermission(Permission.TEST_CASES_RECOMMENDED_INDEX)
    public ResponseEntity<List<TestCaseResponseDTO>> getAll(
            @RequestParam(value = "businessSectorId", required = false) String businessSectorId,
            @RequestParam(value = "testTypeId", required = false) String testTypeId,
            @RequestParam(value = "serviceId", required = false) String serviceId,
            @RequestParam(value = "testStandardTransversalId", required = false) String testStandardTransversalId,
            @RequestParam(value = "word", required = false) String word) {
        return ResponseEntity
                .ok(service.getAll(businessSectorId, testTypeId, serviceId, testStandardTransversalId, word));
    }

    @GetMapping("/all")
    @RequirePermission(Permission.TEST_CASES_RECOMMENDED_INDEX)
    //@RequirePermission(Permission.TEST_CASES_RECOMMENDED_INDEX)
    public ResponseEntity<List<TestCaseResponseDTO>> getAllTestCases() {
        return ResponseEntity.ok(service.getAllTestCases());
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.TEST_CASES_RECOMMENDED_INDEX)
    public ResponseEntity<TestCaseResponseDTO> getById(@PathVariable String id) {
        // Validación manual de organización cruzada
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        String userEmail = auth.getName();
        com.kraken.models.User user = userRepository.findByEmail(userEmail).orElseThrow();
        com.kraken.models.Organization userOrg = user.getDefaultOrganization();

        com.kraken.models.TestCase testCase = testCaseRepository.findById(id).orElse(null);
        if (testCase == null || testCase.getCreatedBy() == null || testCase.getCreatedBy().getDefaultOrganization() == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).build();
        }
        com.kraken.models.Organization caseOrg = testCase.getCreatedBy().getDefaultOrganization();
        if (!userOrg.getId().equals(caseOrg.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(service.getById(id));
    }

    @PostMapping
    @CheckOrganizationActive
    @RequirePermission(Permission.TEST_CASES_RECOMMENDED_EDIT)
    public ResponseEntity<TestCaseResponseDTO> create(@Valid @RequestBody TestCaseRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    @CheckOrganizationActive
    @RequirePermission(Permission.TEST_CASES_RECOMMENDED_EDIT)
    public ResponseEntity<TestCaseResponseDTO> update(@PathVariable String id,
            @Valid @RequestBody TestCaseRequestDTO request) {
        // Validación manual de organización cruzada
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        String userEmail = auth.getName();
        com.kraken.models.User user = userRepository.findByEmail(userEmail).orElseThrow();
        com.kraken.models.Organization userOrg = user.getDefaultOrganization();

        com.kraken.models.TestCase testCase = testCaseRepository.findById(id).orElse(null);
        if (testCase == null || testCase.getCreatedBy() == null || testCase.getCreatedBy().getDefaultOrganization() == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).build();
        }
        com.kraken.models.Organization caseOrg = testCase.getCreatedBy().getDefaultOrganization();
        if (!userOrg.getId().equals(caseOrg.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(service.update(id, request));
    }

    @PostMapping("/{id}/discard")
    @RequirePermission(Permission.TEST_CASES_RECOMMENDED_DELETE)
    public ResponseEntity<ApiResponse<Object>> discardWithReason(
                @PathVariable String id, 
            @Valid @RequestBody DiscardReasonDTO request) {
        try {
            // Usar el método deleteWithReason para pasar la razón personalizada
                service.deleteWithReason(id, request.getReason());
            
            return ResponseEntity.status(HttpStatus.NO_CONTENT)
                    .body(ApiResponse.builder()
                            .success(true)
                            .message(ApiResponseUtil.getMensajeGlobal(
                                    HttpStatus.NO_CONTENT.value(), "test case"))
                            .status(HttpStatus.NO_CONTENT.value())
                            .build());
        } catch (Exception e) {
            String technicalMsg = e.getMessage() != null ? e.getMessage() : "";
            boolean isDbError = technicalMsg.toLowerCase().contains("sql")
                    || technicalMsg.toLowerCase().contains("database")
                    || technicalMsg.toLowerCase().contains("constraint")
                    || technicalMsg.toLowerCase().contains("jdbc")
                    || technicalMsg.toLowerCase().contains("hibernate")
                    || technicalMsg.toLowerCase().contains("could not execute statement");
            String userMessage = ApiResponseUtil.getMensajeGlobal(HttpStatus.BAD_REQUEST.value(), "test case");
            String errorMsg = isDbError ? "Error de base de datos" : technicalMsg;
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.builder()
                            .success(false)
                            .message(userMessage)
                            .status(HttpStatus.BAD_REQUEST.value())
                            .errors(List.of(Map.of(
                                    "field", "general",
                                    "message", errorMsg)))
                            .build());
        }
    }

    @DeleteMapping("/{id}")
    @CheckOrganizationActive
    @RequirePermission(Permission.TEST_CASES_RECOMMENDED_DELETE)
    public ResponseEntity<ApiResponse<Object>> delete(@PathVariable String id) {
        // Validación manual de organización cruzada
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        String userEmail = auth.getName();
        com.kraken.models.User user = userRepository.findByEmail(userEmail).orElseThrow();
        com.kraken.models.Organization userOrg = user.getDefaultOrganization();

        com.kraken.models.TestCase testCase = testCaseRepository.findById(id).orElse(null);
        if (testCase == null || testCase.getCreatedBy() == null || testCase.getCreatedBy().getDefaultOrganization() == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).build();
        }
        com.kraken.models.Organization caseOrg = testCase.getCreatedBy().getDefaultOrganization();
        if (!userOrg.getId().equals(caseOrg.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        try {
            service.delete(id);
            return ResponseEntity.status(HttpStatus.NO_CONTENT)
                .body(ApiResponse.builder()
                    .success(true)
                    .message(ApiResponseUtil.getMensajeGlobal(
                        HttpStatus.NO_CONTENT.value(), "test case"))
                    .status(HttpStatus.NO_CONTENT.value())
                    .build());
        } catch (Exception e) {
            String technicalMsg = e.getMessage() != null ? e.getMessage() : "";
            boolean isDbError = technicalMsg.toLowerCase().contains("sql")
                || technicalMsg.toLowerCase().contains("database")
                || technicalMsg.toLowerCase().contains("constraint")
                || technicalMsg.toLowerCase().contains("jdbc")
                || technicalMsg.toLowerCase().contains("hibernate")
                || technicalMsg.toLowerCase().contains("could not execute statement");
            String userMessage = ApiResponseUtil.getMensajeGlobal(HttpStatus.BAD_REQUEST.value(), "test case");
            String errorMsg = isDbError ? "Error de base de datos" : technicalMsg;
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.builder()
                    .success(false)
                    .message(userMessage)
                    .status(HttpStatus.BAD_REQUEST.value())
                    .errors(List.of(Map.of(
                        "field", "general",
                        "message", errorMsg)))
                    .build());
        }
    }

    @PostMapping("/{id}/approve")
    @RequirePermission(Permission.TEST_CASES_RECOMMENDED_APPROVE)
    public ResponseEntity<TestCaseResponseDTO> approve(@PathVariable String id) {
        return ResponseEntity.ok(service.approve(id));
    }

    @PostMapping("/{id}/disapprove")
    @RequirePermission(Permission.TEST_CASES_RECOMMENDED_APPROVE)
    public ResponseEntity<TestCaseResponseDTO> disapprove(@PathVariable String id) {
        return ResponseEntity.ok(service.disapprove(id));
    }

    @PostMapping("/recommend")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_RECOMMEND)
    public ResponseEntity<com.fasterxml.jackson.databind.node.ObjectNode> recommend(
            @Valid @RequestBody TestCaseRecommendRequestDTO request) {
        // Validación de organización cruzada
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        String userEmail = auth.getName();
        com.kraken.models.User user = userRepository.findByEmail(userEmail).orElseThrow();
        com.kraken.models.Organization userOrg = user.getDefaultOrganization();
        
        com.kraken.models.TestCaseRequest testCaseRequest = testCaseRequestRepository.findByRequestId(request.requestId()).orElse(null);
        if (testCaseRequest == null || testCaseRequest.getUser() == null || testCaseRequest.getUser().getDefaultOrganization() == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).build();
        }
        com.kraken.models.Organization requestOrg = testCaseRequest.getUser().getDefaultOrganization();
        if (!userOrg.getId().equals(requestOrg.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        
        return ResponseEntity.ok(service.recommend(request.requestId(), request.index()));
    }
}
