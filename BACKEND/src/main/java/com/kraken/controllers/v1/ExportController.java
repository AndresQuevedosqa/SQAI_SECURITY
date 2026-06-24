package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.dto.requests.v1.RetryExportRequestDTO;
import com.kraken.dto.requests.v1.UnlockTestCaseRequestDTO;
import com.kraken.dto.responses.v1.ExportBatchResponseDTO;
import com.kraken.dto.responses.v1.ExportCaseResultResponseDTO;
import com.kraken.dto.responses.v1.ExportAuditItemResponseDTO;
import com.kraken.dto.responses.v1.ExportHistoryItemResponseDTO;
import com.kraken.dto.responses.v1.ExportStatusResponseDTO;
import com.kraken.dto.responses.v1.UnlockTestCaseResponseDTO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kraken.enums.JobStatus;
import com.kraken.enums.Permission;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.services.v1.AclService;
import com.kraken.services.v1.AsyncTaskService;
import com.kraken.services.v1.CaseLockService;
import com.kraken.services.v1.ExportService;
import com.kraken.utilities.SecurityUtils;
import com.kraken.security.OrgAccessValidatorFactory;
import com.kraken.security.OrgAccessValidator;
import com.kraken.security.JwtAccessContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * FEAT-06 B-19: Controlador de exportación de casos de prueba a proveedores externos.
 *
 * <ul>
 *   <li>POST /api/v1/test-cases/export          — lote completo</li>
 *   <li>POST /api/v1/test-cases/{id}/retry-export — reintento individual</li>
 *   <li>POST /api/v1/test-cases/{id}/unlock      — desbloqueo (solo Administrador)</li>
 * </ul>
 *
 * Los permisos de módulo se aplican por interceptor con @RequirePermission.
 */
@RestController
@RequestMapping("/api/v1/test-cases")
@RequiredArgsConstructor

public class ExportController {

    private final ExportService exportService;
    private final CaseLockService caseLockService;
    private final AclService aclService;
    private final SecurityUtils securityUtils;
    private final OrgAccessValidatorFactory orgAccessValidatorFactory;
    private final AsyncTaskService asyncTaskService;
    private final ObjectMapper objectMapper;

    /**
     * Flag para el patrón async del export (BUG-04: SWA Linked Backend corta a los 45s
     * y lotes grandes de export a Jira/Azure superan ese tiempo). Default {@code false}
     * = comportamiento síncrono legacy, sin regresión. Activar con
     * {@code export.async-enabled=true} cuando se valide.
     */
    @Value("${export.async-enabled:false}")
    private boolean exportAsyncEnabled;

    // ─────────────────────────────────────────────────────────────────────
    // POST /api/v1/test-cases/export
    // CT-07: response incluye execution_batch_id, results[], operation_status
    // CT-08: respuesta no contiene campos de credenciales
    // ─────────────────────────────────────────────────────────────────────

    @PostMapping("/export")
    @RequirePermission({Permission.EXTERNAL_INTEGRATIONS_INDEX, Permission.TEST_CASE_GENERATOR_PROCESS})
    public ResponseEntity<?> exportTestCases(
            @RequestBody ExportTestCasesRequestDTO request) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = resolveOrganizationId(user);
        String userId = user.getId();
        // Validación de acceso organizacional
        OrgAccessValidator orgAccessValidator = orgAccessValidatorFactory.create();
        orgAccessValidator.validate(new JwtAccessContext() {
            @Override public String getOrganizationId() { return user.getDefaultOrganization() != null ? user.getDefaultOrganization().getId() : null; }
            @Override public boolean hasRole(String roleName) { return user.hasRole(roleName); }
            @Override public boolean isCrossOrgAccess() { return false; }
            @Override public String getUserId() { return user.getId(); }
        }, orgId);

        // Async (flag OFF por defecto): evita el timeout fijo de 45s del SWA en lotes
        // grandes. El permiso y la validación org ya corrieron arriba (síncrono).
        if (exportAsyncEnabled) {
            return submitAsyncExport(request, userId, orgId);
        }

        ExportBatchResponseDTO result = exportService.executeExport(request, userId, orgId);
        return ResponseEntity.ok(result);
    }

    /**
     * Submit async del export: encola {@code executeExport} en un AsyncTask y responde
     * 202 + requestId. El SecurityContext NO se hereda en el {@code @Async}, por eso
     * {@code userId}/{@code orgId} se resuelven AQUÍ (request thread) y se pasan al
     * Callable. El frontend ({@code postWithAsyncTask}) detecta el 202 y pollea
     * {@code /api/v1/async-tasks/{id}}; {@code data.result} es el mismo
     * {@code ExportBatchResponseDTO} que devuelve el modo síncrono.
     */
    private ResponseEntity<JsonNode> submitAsyncExport(ExportTestCasesRequestDTO request,
                                                       String userId, String orgId) {
        String taskId = asyncTaskService.submit("EXPORT", userId, () ->
                objectMapper.writeValueAsString(exportService.executeExport(request, userId, orgId)));

        ObjectNode data = objectMapper.createObjectNode();
        data.put("requestId", taskId);
        data.put("status", JobStatus.PENDING.name());
        data.put("statusUrl", "/api/v1/async-tasks/" + taskId);
        ObjectNode body = objectMapper.createObjectNode();
        body.put("success", true);
        body.put("status", 202);
        body.set("data", data);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .header("X-Request-Id", taskId)
                .body(body);
    }

    // ─────────────────────────────────────────────────────────────────────
    // POST /api/v1/test-cases/{id}/retry-export
    // ─────────────────────────────────────────────────────────────────────

    @PostMapping("/{id}/retry-export")
    @RequirePermission({Permission.EXTERNAL_INTEGRATIONS_INDEX, Permission.TEST_CASE_GENERATOR_PROCESS})
    public ResponseEntity<ExportCaseResultResponseDTO> retryExport(
            @PathVariable String id,
            @Valid @RequestBody RetryExportRequestDTO request) {

        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = resolveOrganizationId(user);
        String userId = user.getId();
        // Validación de acceso organizacional
        OrgAccessValidator orgAccessValidator = orgAccessValidatorFactory.create();
        orgAccessValidator.validate(new JwtAccessContext() {
            @Override public String getOrganizationId() { return user.getDefaultOrganization() != null ? user.getDefaultOrganization().getId() : null; }
            @Override public boolean hasRole(String roleName) { return user.hasRole(roleName); }
            @Override public boolean isCrossOrgAccess() { return false; }
            @Override public String getUserId() { return user.getId(); }
        }, orgId);
        ExportCaseResultResponseDTO result = exportService.retryExport(id, request, userId, orgId);
        return ResponseEntity.ok(result);
    }

    // ─────────────────────────────────────────────────────────────────────
    // POST /api/v1/test-cases/{id}/unlock
    // Solo Administrador. CT-11: sin unlock_reason → 400.
    // ─────────────────────────────────────────────────────────────────────

        @PostMapping("/{id}/unlock")
        public ResponseEntity<UnlockTestCaseResponseDTO> unlockTestCase(
            @PathVariable String id,
            @RequestBody UnlockTestCaseRequestDTO request) {

        User user = securityUtils.getCurrentAuthenticatedUser();
        resolveOrganizationId(user);

        if (request == null || request.getUnlockReason() == null
            || request.getUnlockReason().isBlank()
            || request.getUnlockReason().trim().length() < 10) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "unlock_reason must be at least 10 characters");
        }

        if (!user.hasRole("ADMIN") && !user.hasRole("ADMINISTRATOR")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Only Administrators can unlock test cases");
        }

        caseLockService.unlock(id, user.getId(), request.getUnlockReason().trim());

        return ResponseEntity.ok(new UnlockTestCaseResponseDTO(
            false, false, user.getId(), LocalDateTime.now(), request.getUnlockReason().trim(), id));
        }

    @GetMapping("/export/history/batch/{executionBatchId}")
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<List<ExportHistoryItemResponseDTO>> getHistoryByBatch(
            @PathVariable String executionBatchId) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = resolveOrganizationId(user);
        List<ExportHistoryItemResponseDTO> result = exportService.getHistoryByBatch(executionBatchId, orgId);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/export/history")
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<Page<ExportHistoryItemResponseDTO>> getExportHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = resolveOrganizationId(user);
        String userId = user.getId();

        boolean includeAllOrganization = aclService.hasPermission(user, Permission.QUALITY_REPORTS_INDEX);
        Page<ExportHistoryItemResponseDTO> result = exportService.getExportHistory(
            orgId,
            userId,
            includeAllOrganization,
            page,
            normalizeSize(size)
        );

        return ResponseEntity.ok(result);
    }

    @GetMapping("/export/audit")
    @RequirePermission(Permission.QUALITY_REPORTS_INDEX)
    public ResponseEntity<Page<ExportAuditItemResponseDTO>> getExportAudit(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String operationStatus,
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) java.time.LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) java.time.LocalDate to) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = resolveOrganizationId(user);

        LocalDateTime fromDateTime = from != null ? from.atStartOfDay() : null;
        LocalDateTime toDateTime = to != null ? to.atTime(23, 59, 59) : null;

        Page<ExportAuditItemResponseDTO> result = exportService.getExportAudit(
            orgId,
            page,
            normalizeSize(size),
            operationStatus,
            provider,
            fromDateTime,
            toDateTime
        );

        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}/export-status")
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<ExportStatusResponseDTO> getExportStatus(
            @PathVariable String id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = resolveOrganizationId(user);

        ExportStatusResponseDTO result = exportService.getExportStatus(id, orgId, page, normalizeSize(size));
        return ResponseEntity.ok(result);
    }

    private String resolveOrganizationId(User user) {
        Organization org = user.getDefaultOrganization();
        if (org == null || org.getId() == null || org.getId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Authenticated user has no default organization");
        }
        return org.getId();
    }

    private int normalizeSize(int size) {
        return Math.max(1, Math.min(size, 100));
    }
}
