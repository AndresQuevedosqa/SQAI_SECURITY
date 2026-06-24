package com.kraken.controllers.v1;

import com.kraken.annotations.CheckOrganizationActive;
import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.TestAutomationRequestDTO;
import com.kraken.dto.responses.v1.SelfHealingExecutionResponseDTO;
import com.kraken.dto.responses.v1.TestAutomationResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.TestAutomationServiceInterface;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.Resource;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@RestController
@RequestMapping("/api/v1/test-automations")
@RequiredArgsConstructor
public class TestAutomationController {
    private final TestAutomationServiceInterface testAutomationService;

    // Operaciones CRUD básicas
    @GetMapping
    @RequirePermission(Permission.AUTOMATIONS_INDEX)
    public ResponseEntity<List<TestAutomationResponseDTO>> getAllTestAutomations() {
        return ResponseEntity.ok(testAutomationService.getAllTestAutomations());
    }

    @GetMapping("/user/{userId}")
    @RequirePermission(Permission.AUTOMATIONS_INDEX)
    public ResponseEntity<List<TestAutomationResponseDTO>> getTestAutomationsByUser(@PathVariable String userId) {
        return ResponseEntity.ok(testAutomationService.getTestAutomationsByUser(userId));
    }

    @GetMapping("/view/{viewId}")
    @RequirePermission(Permission.AUTOMATIONS_INDEX)
    public ResponseEntity<List<TestAutomationResponseDTO>> getTestAutomationsByLibraryView(@PathVariable String viewId) {
        return ResponseEntity.ok(testAutomationService.getTestAutomationsByLibraryView(viewId));
    }

    @PostMapping("/create")
    @CheckOrganizationActive
    @RequirePermission(Permission.AUTOMATIONS_CREATE)
    public ResponseEntity<TestAutomationResponseDTO> createTestAutomation(
            @Valid @RequestBody TestAutomationRequestDTO dto) {
        TestAutomationResponseDTO response = testAutomationService.createTestAutomation(dto);
        testAutomationService.createFeature(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Operaciones de ejecución y reportes
    @GetMapping("/report/{testName}")
    //@RequirePermission(Permission.AUTOMATIONS_REPORT)
    public ResponseEntity<Resource> getHtmlReport(@PathVariable String testName) {
        if (testName == null) {
            return testAutomationService.getHtmlReport("overview");
        }
        return testAutomationService.getHtmlReport(testName);
    }

    @GetMapping("/generate-report/{testAutomationExecutionId}")
    //@RequirePermission(Permission.AUTOMATIONS_REPORT)
    public ResponseEntity<Resource> getHtmlReportByexecution(@PathVariable String testAutomationExecutionId) {
        return testAutomationService.regenerateReportFromExecutionId(testAutomationExecutionId);
    }

    @PostMapping("/execute")
    @CheckOrganizationActive
    @RequirePermission(Permission.AUTOMATIONS_EXECUTE)
    public ResponseEntity<String> executeTest(@Valid @RequestBody ExecuteTestRequest req) {
            return testAutomationService.executeTest(req.testName(), req.executionMode(), req.environmentTest());
    }

        @PostMapping("/execute/self-healing")
        @CheckOrganizationActive
        @RequirePermission(Permission.AUTOMATIONS_EXECUTE)
        public ResponseEntity<SelfHealingExecutionResponseDTO> executeTestWithSelfHealing(@Valid @RequestBody ExecuteTestRequest req) {
        return testAutomationService.executeTestWithSelfHealing(
            req.testName(),
            req.executionMode(),
            req.environmentTest());
        }

    /** Modo de ejecución solicitado por el frontend */
    public enum ExecutionMode {
        REMOTE,        // Ejecutar enseguida en el Grid
        LOCAL_PENDING  // Guardar como “pendiente para runner local”
    }

    @JsonIgnoreProperties(ignoreUnknown = true) public record ExecuteTestRequest(
            @NotBlank String testName,
            ExecutionMode executionMode,
            @NotBlank String environmentTest
    ) { }


    @GetMapping("/logs")
    @RequirePermission(Permission.AUTOMATIONS_HISTORY)
    public ResponseEntity<String> getTestLogs(@RequestParam String testName) {
        return testAutomationService.getTestLogs(testName);
    }

    @GetMapping(value = "/logs/stream", produces = "text/event-stream")
    //@RequirePermission(Permission.AUTOMATIONS_EXECUTESTEPS)
    public SseEmitter streamLogs(@RequestParam String testName) {
        return testAutomationService.streamLogs(testName);
    }

    /* ─────────────────────────── Features ─────────────────────────── */

    @PostMapping("/features")
    @CheckOrganizationActive
    @RequirePermission(Permission.AUTOMATIONS_EDIT)
    public ResponseEntity<String> createFeature(@Valid @RequestBody TestAutomationRequestDTO dto) {
        return testAutomationService.createFeature(dto);
    }

    @PutMapping("/features")
    @CheckOrganizationActive
    @RequirePermission(Permission.AUTOMATIONS_EDIT)
    public ResponseEntity<String> updateFeature(@Valid @RequestBody TestAutomationRequestDTO dto) {
        return testAutomationService.updateFeature(dto);
    }

    @GetMapping("/features")
    @RequirePermission(Permission.AUTOMATIONS_VIEW)
    public ResponseEntity<TestAutomationResponseDTO> readFeature(@RequestParam String testName) {
        return testAutomationService.readFeature(testName);
    }

    /* ────────────────────────────── AI ────────────────────────────── */

    @PostMapping("/chat")
    public ResponseEntity<TestAutomationResponseDTO> chatWithAI(@Valid @RequestBody TestAutomationRequestDTO dto) {
        return testAutomationService.chatWithAI(dto);
    }

    /* ─────────────────────────── Step Library ─────────────────────────── */

    @GetMapping("/steps")
    @CheckOrganizationActive
    @RequirePermission(Permission.AUTOMATIONS_EXECUTESTEPS)
    public ResponseEntity<List<TestAutomationResponseDTO.StepDefinitionDTO>> getStepsFromAnnotations(
            @RequestParam("type") String type) {
        return testAutomationService.getStepsFromAnnotations(type);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TestAutomationResponseDTO> getById(@PathVariable String id) {
        return ResponseEntity.ok(testAutomationService.getTestAutomationById(id));
    }

    @DeleteMapping("/{id}")
    @RequirePermission(Permission.AUTOMATIONS_DELETE)
    public ResponseEntity<Void> delete(@PathVariable String id) {
        testAutomationService.deleteTestAutomation(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping ("/cancel/{executionId}")
    public ResponseEntity<?> cancelExecution(@PathVariable String executionId){
        boolean canceled = testAutomationService.cancelExecution(executionId);
        if (canceled) {
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "La ejecución fue detenida/cancelada correctamente"
            ));
        } else {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false,
                    "message", "No fue posible cancelar, la ejecución terminó o ya no existe"
            ));
        }
    }
}
