package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.SelfHealingExecutionRecordRequestDTO;
import com.kraken.dto.requests.v1.TestAutomationExecutionRequestDTO;
import com.kraken.dto.responses.v1.SelfHealingExecutionRecordResponseDTO;
import com.kraken.dto.responses.v1.TestAutomationExecutionResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.SelfHealingExecutionRecordServiceInterface;
import com.kraken.services.v1.TestAutomationExecutionServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Controlador REST para la gestión de ejecuciones de automatización de pruebas.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Obtener todas las ejecuciones, con opción de limitar la cantidad de resultados.</li>
 *   <li>Obtener ejecuciones de forma paginada, indicando página y tamaño.</li>
 *   <li>Crear una nueva ejecución de automatización de pruebas.</li>
 *   <li>Consultar una ejecución específica por su ID.</li>
 *   <li>Listar todas las ejecuciones asociadas a un ID de automatización de pruebas.</li>
 *   <li>Actualizar una ejecución existente.</li>
 *   <li>Eliminar una ejecución por su ID.</li>
 *   <li>Gestionar registros de self-healing asociados a una ejecución.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/test-automation-executions")
@RequiredArgsConstructor
public class TestAutomationExecutionController {

    private final TestAutomationExecutionServiceInterface executionService;
    private final SelfHealingExecutionRecordServiceInterface selfHealingExecutionRecordService;

    @GetMapping
    @RequirePermission(Permission.AUTOMATIONS_HISTORY)
    public ResponseEntity<List<TestAutomationExecutionResponseDTO>> getAllExecutions(
            @RequestParam(defaultValue = "0") int limitResult) {
        List<TestAutomationExecutionResponseDTO> executions = executionService.getAllExecutions(limitResult);
        return ResponseEntity.ok(executions);
    }

    @GetMapping("/paginated")
    @RequirePermission(Permission.AUTOMATIONS_HISTORY)
    public ResponseEntity<Page<TestAutomationExecutionResponseDTO>> getAllExecutionsPaginated(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {

        Page<TestAutomationExecutionResponseDTO> executions = executionService.getAllExecutionsPaginated(page, size);

        return ResponseEntity.ok(executions);
    }

    @GetMapping("/history")
    @RequirePermission(Permission.AUTOMATIONS_HISTORY)
    public ResponseEntity<Page<TestAutomationExecutionResponseDTO>> getExecutionHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String user,
            @RequestParam(required = false) String script) {

        Page<TestAutomationExecutionResponseDTO> executions = executionService.getExecutionHistory(
                page,
                size,
                fromDate,
                toDate,
                user,
                script);

        return ResponseEntity.ok(executions);
    }

    @PostMapping
    public ResponseEntity<TestAutomationExecutionResponseDTO> createExecution(
            @Valid @RequestBody TestAutomationExecutionRequestDTO request) {
        TestAutomationExecutionResponseDTO response = executionService.createExecution(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.AUTOMATIONS_SEARCH_BY_ID)
    public ResponseEntity<TestAutomationExecutionResponseDTO> getExecutionById(@PathVariable String id) {
        return ResponseEntity.ok(executionService.getExecutionById(id));
    }

    @GetMapping("/test-automation/{testAutomationId}")
    public ResponseEntity<List<TestAutomationExecutionResponseDTO>> getExecutionsByTestAutomation(
            @PathVariable String testAutomationId) {
        return ResponseEntity.ok(executionService.getExecutionsByTestAutomation(testAutomationId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TestAutomationExecutionResponseDTO> updateExecution(
            @PathVariable String id,
            @Valid @RequestBody TestAutomationExecutionRequestDTO request) {
        return ResponseEntity.ok(executionService.updateExecution(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteExecution(@PathVariable String id) {
        executionService.deleteExecution(id);
        return ResponseEntity.noContent().build();
    }

    /* ─────────────────── Self-Healing Execution Records ─────────────────── */

    /**
     * Obtiene todos los registros de self-healing asociados a una ejecución específica.
     * Cada registro contiene los locators originales y los corregidos en formato JSON.
     */
    @GetMapping("/{executionId}/self-healing")
    @RequirePermission(Permission.AUTOMATIONS_HISTORY)
    public ResponseEntity<List<SelfHealingExecutionRecordResponseDTO>> getSelfHealingRecords(
            @PathVariable String executionId) {
        return ResponseEntity.ok(selfHealingExecutionRecordService.getByExecutionId(executionId));
    }

    /**
     * Crea un nuevo registro de self-healing vinculado a una ejecución.
     * El front puede enviar múltiples locators antiguos y nuevos en formato de lista.
     */
    @PostMapping("/{executionId}/self-healing")
    @RequirePermission(Permission.AUTOMATIONS_EXECUTE)
    public ResponseEntity<SelfHealingExecutionRecordResponseDTO> createSelfHealingRecord(
            @PathVariable String executionId,
            @Valid @RequestBody SelfHealingExecutionRecordRequestDTO request) {
        request.setExecutionId(executionId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(selfHealingExecutionRecordService.createRecord(request));
    }

    /**
     * Obtiene un registro de self-healing por su ID.
     */
    @GetMapping("/self-healing/{selfHealingId}")
    @RequirePermission(Permission.AUTOMATIONS_SEARCH_BY_ID)
    public ResponseEntity<SelfHealingExecutionRecordResponseDTO> getSelfHealingRecordById(
            @PathVariable String selfHealingId) {
        return ResponseEntity.ok(selfHealingExecutionRecordService.getById(selfHealingId));
    }
}
