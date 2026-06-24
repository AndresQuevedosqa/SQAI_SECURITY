package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.enums.Permission;
import com.kraken.utilities.SecurityUtils;
import com.kraken.models.Organization;
import com.performance.scriptsPerformance.dto.CreateScriptDto;
import com.performance.scriptsPerformance.dto.BulkDeleteScriptsRequestDto;
import com.performance.scriptsPerformance.dto.CreateAssertionDto;
import com.performance.scriptsPerformance.dto.CreateCollectionDto;
import com.performance.scriptsPerformance.dto.CreateExtractorDto;
import com.performance.scriptsPerformance.dto.CreateScriptFromTemplateDto;
import com.performance.scriptsPerformance.dto.CreateSecretDto;
import com.performance.scriptsPerformance.dto.CreateStepDto;
import com.performance.scriptsPerformance.dto.CreateScriptVariableDto;
import com.performance.scriptsPerformance.dto.CollectionExecutionResultDto;
import com.performance.scriptsPerformance.dto.ExecutionComparisonDto;
import com.performance.scriptsPerformance.dto.ExecutionProgressDto;
import com.performance.scriptsPerformance.dto.ImportResultDto;
import com.performance.scriptsPerformance.dto.InitiateCollectionExecutionDto;
import com.performance.scriptsPerformance.dto.ImportScriptRequestDto;
import com.performance.scriptsPerformance.dto.InitiateExecutionDto;
import com.performance.scriptsPerformance.dto.JmeterExportDto;
import com.performance.scriptsPerformance.dto.SaveScriptRequestDto;
import com.performance.scriptsPerformance.dto.PerformanceCollectionDto;
import com.performance.scriptsPerformance.dto.PerformanceOrganizationAssetsDto;
import com.performance.scriptsPerformance.dto.PerformanceExecutionDto;
import com.performance.scriptsPerformance.dto.PerformanceExecutionResultDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptAuthDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptDto;
import com.performance.scriptsPerformance.dto.PerformanceParentScriptViewDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptSummaryDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptHttpConfigDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptProxyDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptStepDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptStepAuthDto;
import com.performance.scriptsPerformance.dto.PerformanceTemplateDto;
import com.performance.scriptsPerformance.dto.ResultsComparisonDto;
import com.performance.scriptsPerformance.dto.SavedScriptDto;
import com.performance.scriptsPerformance.dto.SaveExecutionRequestDto;
import com.performance.scriptsPerformance.dto.ScriptExecutionHistoryDto;
import com.performance.scriptsPerformance.dto.ScriptExecutionSyncResponseDto;
import com.performance.scriptsPerformance.dto.ScriptVariableDto;
import com.performance.scriptsPerformance.dto.UpdateScriptVariableDto;
import com.performance.scriptsPerformance.dto.SmokeTestReportDto;
import com.performance.scriptsPerformance.dto.UpdateAssertionDto;
import com.performance.scriptsPerformance.dto.UpdateCollectionDto;
import com.performance.scriptsPerformance.dto.UpdateExtractorDto;
import com.performance.scriptsPerformance.dto.UpdateScriptDto;
import com.performance.scriptsPerformance.dto.UpdateStepDto;
import com.performance.scriptsPerformance.dto.UpdateScriptStatusRequestDto;
import com.performance.scriptsPerformance.dto.UpdateSecretDto;
import com.performance.scriptsPerformance.entity.PerformanceScriptAssertion;
import com.performance.scriptsPerformance.entity.PerformanceScriptExtractor;
import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import com.performance.scriptsPerformance.entity.PerformanceScriptStepAuth;
import com.performance.scriptsPerformance.enums.ScriptStatus;
import com.performance.scriptsPerformance.exception.ScriptValidationException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepAuthRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import com.performance.scriptsPerformance.service.PerformanceExecutionService;
import com.performance.scriptsPerformance.service.PerformanceImportService;
import com.performance.scriptsPerformance.service.PerformanceJmeterExportService;
import com.performance.scriptsPerformance.service.PerformanceCollectionService;
import com.performance.scriptsPerformance.service.PerformanceResultsService;
import com.performance.scriptsPerformance.service.PerformanceSavedScriptService;
import com.performance.scriptsPerformance.service.PerformanceScriptCaseService;
import com.performance.scriptsPerformance.service.PerformanceScriptService;
import com.performance.scriptsPerformance.service.PerformanceSecretService;
import com.performance.scriptsPerformance.service.PerformanceScriptVariableService;
import com.performance.scriptsPerformance.service.PerformanceTemplateService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/performance")
@RequiredArgsConstructor
public class PerformanceController {

    private final PerformanceScriptService scriptService;
    private final PerformanceImportService importService;
    private final PerformanceTemplateService templateService;
    private final PerformanceSecretService secretService;
    private final PerformanceExecutionService executionService;
    private final PerformanceCollectionService collectionService;
    private final PerformanceScriptCaseService caseService;
    private final PerformanceResultsService resultsService;
    private final PerformanceSavedScriptService savedScriptService;
    private final PerformanceScriptVariableService scriptVariableService;
    private final PerformanceJmeterExportService jmeterExportService;
    private final PerformanceScriptStepRepository stepRepository;
    private final PerformanceScriptStepAuthRepository stepAuthRepository;
    private final SecurityUtils securityUtils;

    @PostMapping("/scripts")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_CREATE)
    public ResponseEntity<PerformanceScriptDto> createScript(
            @Valid @RequestBody CreateScriptDto request) {
        // Extraer usuario autenticado del JWT token
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String currentUserId = currentUser.getId();
        
        // Obtener la organizaciÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¾Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Â¦Ãƒâ€šÃ‚Â¡ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€¦Ã‚Â¡ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â³n por defecto del usuario
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizaciÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¾Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Â¦Ãƒâ€šÃ‚Â¡ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€¦Ã‚Â¡ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â³n asignada");
        }
        String organizationId = defaultOrg.getId();
        
        log.info("[PerformanceController] createScript org={} user={}", organizationId, currentUserId);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(scriptService.createScript(request, organizationId, currentUserId));
    }

    @PostMapping("/collections")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceCollectionDto> createCollection(
            @RequestBody CreateCollectionDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(collectionService.createCollection(request, organizationId, currentUserId));
    }

    @GetMapping("/collections")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<Page<PerformanceCollectionDto>> listCollections(
            @RequestParam String organizationId,
            Pageable pageable) {
        return ResponseEntity.ok(collectionService.listCollectionsByOrganization(organizationId, pageable));
    }

    @GetMapping("/organization/assets")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceOrganizationAssetsDto> getOrganizationAssets() {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizaciÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¾Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Â¦Ãƒâ€šÃ‚Â¡ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€¦Ã‚Â¡ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â³n asignada");
        }

        String organizationId = defaultOrg.getId();
        return ResponseEntity.ok(PerformanceOrganizationAssetsDto.builder()
            .collections(collectionService.listAllCollectionsByOrganization(organizationId))
            .scripts(scriptService.listAllScriptsByOrganization(organizationId))
            .build());
    }

    @GetMapping("/collections/{id}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceCollectionDto> getCollectionDetail(
            @PathVariable String id,
            @RequestParam String organizationId) {
        return ResponseEntity.ok(collectionService.getCollectionDetail(id, organizationId));
    }

    @PutMapping("/collections/{id}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceCollectionDto> editCollection(
            @PathVariable String id,
            @RequestBody UpdateCollectionDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(collectionService.editCollection(id, request, organizationId, currentUserId));
    }

    @DeleteMapping("/collections/{id}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<Void> deleteCollection(
            @PathVariable String id) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        collectionService.deleteCollection(id, context.organizationId(), context.currentUserId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/scripts")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_INDEX)
    public ResponseEntity<Page<PerformanceScriptDto>> listScripts(
            @RequestParam(required = false) ScriptStatus status,
            Pageable pageable) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(scriptService.listScriptsByOrganization(context.organizationId(), status, pageable));
    }

    @GetMapping("/scripts/{id}")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_VIEW)
    public ResponseEntity<PerformanceScriptDto> getScriptDetail(
            @PathVariable String id) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(scriptService.getScriptDetail(id, context.organizationId()));
    }

    @GetMapping("/scripts/{id}/parent-view")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_VIEW)
    public ResponseEntity<PerformanceParentScriptViewDto> getParentScriptView(
            @PathVariable String id) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(scriptService.getParentScriptView(id, context.organizationId()));
    }

    @GetMapping("/scripts/{id}/summary")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_VIEW)
    public ResponseEntity<com.performance.scriptsPerformance.dto.PerformanceScriptSummaryDto> getScriptSummary(
            @PathVariable String id) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizacion asignada");
        }
        return ResponseEntity.ok(scriptService.getScriptSummary(
            id,
            defaultOrg.getId(),
            currentUser.getId(),
            currentUser.getUsername(),
            defaultOrg.getName()
        ));
    }

    @PutMapping("/scripts/{id}")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_EDIT)
    public ResponseEntity<PerformanceScriptDto> editScript(
            @PathVariable String id,
            @Valid @RequestBody UpdateScriptDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(scriptService.editScript(id, request, organizationId, currentUserId));
    }

    @PostMapping("/scripts/{id}/save")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceParentScriptViewDto> saveScript(
            @PathVariable String id,
            @RequestBody(required = false) PerformanceParentScriptViewDto request) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String currentUserId = currentUser.getId();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizacion asignada");
        }
        String organizationId = defaultOrg.getId();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(savedScriptService.saveScript(id, request, organizationId, currentUserId));
    }

    @GetMapping("/scripts/saved")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_VIEW)
    public ResponseEntity<Page<PerformanceParentScriptViewDto>> listSavedScripts(
            @RequestParam String organizationId,
            Pageable pageable) {
        return ResponseEntity.ok(savedScriptService.listSavedScripts(organizationId, pageable));
    }

    @GetMapping("/scripts/saved/summary")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_VIEW)
    public ResponseEntity<Page<PerformanceParentScriptViewDto>> listSavedScriptSummaries(
            @RequestParam(required = false) String organizationId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String scriptType,
            Pageable pageable) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizacion asignada");
        }

        String effectiveOrganizationId = (organizationId != null && !organizationId.isBlank())
            ? organizationId
            : defaultOrg.getId();

        return ResponseEntity.ok(savedScriptService.listSavedSnapshotsWithFilters(
            effectiveOrganizationId,
            name,
            scriptType,
            pageable
        ));
    }

    @GetMapping("/scripts/saved/{savedScriptId}")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_VIEW)
    public ResponseEntity<PerformanceParentScriptViewDto> getSavedScript(
            @PathVariable String savedScriptId) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(savedScriptService.getSavedScript(savedScriptId, context.organizationId()));
    }

    @PutMapping("/scripts/saved/{savedScriptId}")
    //@RequirePermission(Permission.PERFORMANCE_SCRIPTS_EDIT)
    public ResponseEntity<PerformanceParentScriptViewDto> updateSavedScript(
            @PathVariable String savedScriptId,
            @RequestBody(required = false) PerformanceParentScriptViewDto request) {
        log.info("=== PUT /scripts/saved/{} - START ===", savedScriptId);
        log.info("Request body received: {}", request != null ? "NOT NULL" : "NULL");
        if (request != null) {
            log.info("Request name: {}, scriptModel: {}", request.getName(), request.getScriptModel() != null ? "NOT NULL" : "NULL");
        }
        try {
            AuthenticatedRequestContext context = getAuthenticatedRequestContext();
            log.info("Authenticated user: {}, org: {}", context.currentUserId(), context.organizationId());
            PerformanceParentScriptViewDto result = savedScriptService.updateSavedScript(savedScriptId, request, context.organizationId(), context.currentUserId());
            log.info("=== PUT /scripts/saved/{} - SUCCESS ===", savedScriptId);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("=== PUT /scripts/saved/{} - ERROR ===", savedScriptId, e);
            throw e;
        }
    }

    @GetMapping("/scripts/{id}/variables")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<List<ScriptVariableDto>> listScriptVariables(
            @PathVariable String id) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizaciÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¾Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Â¦Ãƒâ€šÃ‚Â¡ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€¦Ã‚Â¡ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â³n asignada");
        }
        String organizationId = defaultOrg.getId();
        return ResponseEntity.ok(scriptVariableService.listVariables(id, organizationId));
    }

    @PostMapping("/scripts/{id}/variables")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<ScriptVariableDto> createScriptVariable(
            @PathVariable String id,
            @RequestBody CreateScriptVariableDto request) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(scriptVariableService.createVariable(id, request, context.organizationId(), context.currentUserId()));
    }

    @GetMapping("/scripts/{id}/steps/{stepId}/variables")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<List<ScriptVariableDto>> listStepVariables(
            @PathVariable String id,
            @PathVariable String stepId) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(scriptVariableService.listVariablesByStep(id, stepId, context.organizationId(), context.currentUserId()));
    }

    @GetMapping("/scripts/{id}/variables/requests")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<List<ScriptVariableDto>> listRequestVariables(
            @PathVariable String id) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(scriptVariableService.listRequestVariables(id, context.organizationId(), context.currentUserId()));
    }

    @GetMapping("/variables/{variableId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<ScriptVariableDto> getScriptVariable(
            @PathVariable String variableId) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(scriptVariableService.getVariable(variableId, context.organizationId()));
    }

    @PutMapping("/variables/{variableId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<ScriptVariableDto> updateScriptVariable(
            @PathVariable String variableId,
            @RequestBody UpdateScriptVariableDto request) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(scriptVariableService.updateVariable(variableId, request, context.organizationId(), context.currentUserId()));
    }

    @DeleteMapping("/variables/{variableId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<Void> deleteScriptVariable(
            @PathVariable String variableId) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        scriptVariableService.deleteVariable(variableId, context.organizationId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/scripts/{id}/steps")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptStep> addStep(
            @PathVariable String id,
            @RequestBody CreateStepDto request) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(caseService.addStep(id, request, context.organizationId(), context.currentUserId()));
    }

    @GetMapping("/scripts/{id}/steps")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<List<PerformanceScriptStep>> listSteps(
            @PathVariable String id,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(caseService.listSteps(id, organizationId, currentUserId));
    }

    @GetMapping("/scripts/{id}/steps/{stepId}/detail")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptStepDto> getStepDetail(
            @PathVariable String id,
            @PathVariable String stepId) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(scriptService.getScriptStepDetail(id, stepId, context.organizationId(), context.currentUserId()));
    }

    @PutMapping("/steps/{stepId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptStep> editStep(
            @PathVariable String stepId,
            @RequestBody UpdateStepDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(caseService.editStep(stepId, request, organizationId, currentUserId));
    }

    @DeleteMapping("/steps/{stepId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<Void> deleteStep(
            @PathVariable String stepId) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        caseService.deleteStep(stepId, context.organizationId(), context.currentUserId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/scripts/{id}/assertions")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptAssertion> addAssertion(
            @PathVariable String id,
            @RequestBody CreateAssertionDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(caseService.addAssertion(id, request, organizationId, currentUserId));
    }

    @GetMapping("/scripts/{id}/assertions")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<List<PerformanceScriptAssertion>> listAssertions(
            @PathVariable String id,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(caseService.listAssertions(id, organizationId, currentUserId));
    }

    @PutMapping("/assertions/{assertionId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptAssertion> editAssertion(
            @PathVariable String assertionId,
            @RequestBody UpdateAssertionDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(caseService.editAssertion(assertionId, request, organizationId, currentUserId));
    }

    @DeleteMapping("/assertions/{assertionId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<Void> deleteAssertion(
            @PathVariable String assertionId,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        caseService.deleteAssertion(assertionId, context.organizationId(), context.currentUserId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/assertions/catalog")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<Map<String, List<String>>> getAssertionsCatalog() {
        return ResponseEntity.ok(Map.of(
            "assertionTypes", List.of("TEXT_RESPONSE", "RESPONSE_CODE"),
            "comparators", List.of("contains", "matches", "equals", "substring", "not", "or")
        ));
    }

    @PostMapping("/scripts/{id}/extractors")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptExtractor> addExtractor(
            @PathVariable String id,
            @RequestBody CreateExtractorDto request) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(caseService.addExtractor(id, request, context.organizationId(), context.currentUserId()));
    }

    @GetMapping("/scripts/{id}/extractors")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<List<PerformanceScriptExtractor>> listExtractors(
            @PathVariable String id,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(caseService.listExtractors(id, organizationId, currentUserId));
    }

    @PutMapping("/extractors/{extractorId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptExtractor> editExtractor(
            @PathVariable String extractorId,
            @RequestBody UpdateExtractorDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(caseService.editExtractor(extractorId, request, organizationId, currentUserId));
    }

    @DeleteMapping("/extractors/{extractorId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<Void> deleteExtractor(
            @PathVariable String extractorId,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        caseService.deleteExtractor(extractorId, context.organizationId(), context.currentUserId());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/scripts/{id}/status")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptDto> updateScriptStatus(
            @PathVariable String id,
            @RequestBody UpdateScriptStatusRequestDto request) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String currentUserId = currentUser.getId();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizaciÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¾Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Â¦Ãƒâ€šÃ‚Â¡ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€¦Ã‚Â¡ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â³n asignada");
        }
        String organizationId = defaultOrg.getId();
        String action = request != null && request.getAction() != null ? request.getAction().trim().toLowerCase() : "";
        if ("ready".equals(action) || "listo".equals(action)) {
            return ResponseEntity.ok(scriptService.markScriptAsReady(id, organizationId, currentUserId));
        }
        if ("archive".equals(action) || "archivar".equals(action)) {
            boolean isLeader = request.getIsLeader() != null && request.getIsLeader();
            return ResponseEntity.ok(scriptService.archiveScript(id, organizationId, currentUserId, isLeader));
        }
        throw new ScriptValidationException("Accion de estado no soportada. Use: ready/archive");
    }

    @DeleteMapping("/scripts/{id}")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_DELETE)
    public ResponseEntity<Void> deleteScript(
            @PathVariable String id) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organización asignada");
        }
        String organizationId = defaultOrg.getId();
        String currentUserId = currentUser.getId();
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        log.info("[PerformanceController] deleteScript org={} user={} script={}", context.organizationId(), context.currentUserId(), id);
        scriptService.deleteScriptCascade(id, context.organizationId(), context.currentUserId());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/scripts")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<Void> bulkDeleteScripts(
            @RequestBody BulkDeleteScriptsRequestDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        if (request != null && request.getScriptIds() != null) {
            request.getScriptIds().forEach(id -> scriptService.deleteScript(id, organizationId, currentUserId));
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = {"/scripts/import", "/import"}, consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.MULTIPART_FORM_DATA_VALUE})
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptDto> importScript(
            @RequestParam(value = "scriptId", required = false) String scriptId,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "content", required = false) String content,
            @RequestParam(value = "format", required = false) String format,
            HttpServletRequest servletRequest) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        String contentType = servletRequest.getContentType() != null ? servletRequest.getContentType().toLowerCase() : "";

        String resolvedScriptId = firstNonBlank(
            scriptId,
            servletRequest.getParameter("scriptId"),
            servletRequest.getParameter("script_id"),
            servletRequest.getParameter("script id")
        );
        String resolvedFormat = firstNonBlank(
            format,
            servletRequest.getParameter("format"),
            servletRequest.getParameter("type"),
            servletRequest.getParameter("importFormat")
        );
        String resolvedContent = firstNonBlank(
            content,
            servletRequest.getParameter("content"),
            servletRequest.getParameter("body"),
            servletRequest.getParameter("collection"),
            servletRequest.getParameter("payload")
        );

        if (contentType.contains(MediaType.MULTIPART_FORM_DATA_VALUE)) {
            MultipartFile resolvedFile = file;
            if ((resolvedFile == null || resolvedFile.isEmpty()) && servletRequest instanceof MultipartHttpServletRequest multipartRequest) {
                for (MultipartFile candidate : multipartRequest.getFileMap().values()) {
                    if (candidate != null && !candidate.isEmpty()) {
                        resolvedFile = candidate;
                        break;
                    }
                }
            }

            if (resolvedFile != null && !resolvedFile.isEmpty()) {
                // Si scriptId está presente: adjuntar al script existente
                if (resolvedScriptId != null && !resolvedScriptId.isBlank()) {
                    return ResponseEntity.ok(importService.importAndAttachToScriptFromUploadedFile(
                            resolvedScriptId,
                            resolvedFile,
                            resolvedFormat,
                            context.organizationId(),
                            context.currentUserId()
                    ));
                }
                // Si scriptId NO está presente: crear nuevo script e importar
                return ResponseEntity.status(HttpStatus.CREATED).body(importService.importToNewScriptFromUploadedFile(
                        resolvedFile,
                        resolvedFormat,
                        context.organizationId(),
                        context.currentUserId()
                ));
            }

            if (resolvedContent != null && !resolvedContent.isBlank()) {
                // Si scriptId está presente: adjuntar al script existente
                if (resolvedScriptId != null && !resolvedScriptId.isBlank()) {
                    return ResponseEntity.ok(importService.importAndAttachToScript(
                            resolvedScriptId,
                            resolvedContent,
                            resolvedFormat,
                            context.organizationId(),
                            context.currentUserId()
                    ));
                }
                // Si scriptId NO está presente: crear nuevo script e importar
                return ResponseEntity.status(HttpStatus.CREATED).body(importService.importToNewScript(
                        resolvedContent,
                        resolvedFormat,
                        context.organizationId(),
                        context.currentUserId()
                ));
            }

            throw new ScriptValidationException("En import multipart debes enviar 'file' o 'content'");
        }

        if (contentType.contains(MediaType.APPLICATION_JSON_VALUE)) {
            try {
                String body = new String(servletRequest.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                ImportScriptRequestDto request = new com.fasterxml.jackson.databind.ObjectMapper().readValue(body, ImportScriptRequestDto.class);
                // Si scriptId está presente: adjuntar al script existente
                if (request.getScriptId() != null && !request.getScriptId().isBlank()) {
                    return ResponseEntity.ok(importService.importAndAttachToScript(
                            request.getScriptId(),
                            request.getContent(),
                            request.getFormat(),
                            context.organizationId(),
                            context.currentUserId()
                    ));
                }
                // Si scriptId NO está presente: crear nuevo script e importar
                return ResponseEntity.status(HttpStatus.CREATED).body(importService.importToNewScript(
                        request.getContent(),
                        request.getFormat(),
                        context.organizationId(),
                        context.currentUserId()
                ));
            } catch (IOException e) {
                throw new ScriptValidationException("No se pudo leer body JSON de import: " + e.getMessage());
            }
        }

        throw new ScriptValidationException("Content-Type no soportado. Use application/json o multipart/form-data");
    }

    private String firstNonBlank(String... values) {
        if (values == null || values.length == 0) {
            return null;
        }

        return Arrays.stream(values)
            .filter(value -> value != null && !value.isBlank())
            .findFirst()
            .orElse(null);
    }

    @GetMapping("/templates")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<java.util.List<PerformanceTemplateDto>> getTemplatesList() {
        return ResponseEntity.ok(templateService.getTemplatesList());
    }

    @GetMapping("/templates/{id}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceTemplateDto> getTemplateDetail(@PathVariable String id) {
        return ResponseEntity.ok(templateService.getTemplateDetail(id));
    }

    @PostMapping("/templates/{id}/create-script")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptDto> createScriptFromTemplate(
            @PathVariable String id,
            @RequestBody CreateScriptFromTemplateDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
            templateService.createScriptFromTemplate(
                id,
                request.getScriptName(),
                request.getUrlBase(),
                request.getEnvironmentId(),
                request.getCollectionId(),
                organizationId,
                currentUserId
            )
        );
    }

    @PostMapping("/secrets")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<?> createSecret(
            @RequestBody CreateSecretDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId,
            @RequestParam(defaultValue = "false") boolean isLeader) {
        if (!isLeader) {
            throw new UnauthorizedScriptAccessException("Solo Lider puede crear secretos");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(secretService.createSecret(request, organizationId, currentUserId));
    }

    @GetMapping("/secrets")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<?> listSecrets(
            @RequestParam String organizationId,
            Pageable pageable) {
        return ResponseEntity.ok(secretService.getSecretsList(organizationId, pageable));
    }

    @PutMapping("/secrets/{id}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<?> updateSecret(
            @PathVariable String id,
            @RequestBody UpdateSecretDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId,
            @RequestParam(defaultValue = "false") boolean isLeader) {
        if (!isLeader) {
            throw new UnauthorizedScriptAccessException("Solo Lider puede editar secretos");
        }
        return ResponseEntity.ok(secretService.updateSecretValue(id, request, organizationId, currentUserId));
    }

    @DeleteMapping("/secrets/{id}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<Void> deleteSecret(
            @PathVariable String id,
            @RequestParam String organizationId,
            @RequestParam String currentUserId,
            @RequestParam(defaultValue = "false") boolean isLeader) {
        if (!isLeader) {
            throw new UnauthorizedScriptAccessException("Solo Lider puede eliminar secretos");
        }
        secretService.deleteSecret(id, organizationId, currentUserId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/scripts/{id}/execute")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<ScriptExecutionSyncResponseDto> initiateExecution(
            @PathVariable String id,
            HttpServletRequest servletRequest) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String currentUserId = currentUser.getId();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizaciÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¾Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Â¦Ãƒâ€šÃ‚Â¡ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€¦Ã‚Â¡ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â³n asignada");
        }
        String organizationId = defaultOrg.getId();

        InitiateExecutionDto normalized;
        try {
            String body = new String(servletRequest.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (body == null || body.isBlank()) {
                normalized = InitiateExecutionDto.builder().build();
            } else {
                normalized = new com.fasterxml.jackson.databind.ObjectMapper().readValue(body, InitiateExecutionDto.class);
            }
        } catch (IOException e) {
            throw new ScriptValidationException("No se pudo leer body JSON de execute: " + e.getMessage());
        }

        normalized.setScriptId(id);
        if (normalized.getExecutionMode() == null || normalized.getExecutionMode().isBlank()) {
            normalized.setExecutionMode("LOAD");
        }
        ScriptExecutionSyncResponseDto result = executionService.executeScriptAndWait(normalized, organizationId, currentUserId);
        // Do not propagate downstream script target HTTP status (e.g. 401) as API auth status.
        // Returning 200 avoids unintended frontend logout flows tied to global 401 interceptors.
        return ResponseEntity.ok(result);
    }

    @PostMapping("/scripts/{id}/steps/{stepId}/execute")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceExecutionResultDto> executeSingleStep(
            @PathVariable String id,
            @PathVariable String stepId,
            @RequestBody(required = false) InitiateExecutionDto request) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String currentUserId = currentUser.getId();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizaciÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¾Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Â¦Ãƒâ€šÃ‚Â¡ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€¦Ã‚Â¡ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â³n asignada");
        }
        String organizationId = defaultOrg.getId();

        InitiateExecutionDto normalized = request != null ? request : InitiateExecutionDto.builder().build();
        normalized.setScriptId(id);
        normalized.setStepId(stepId);
        if (normalized.getExecutionMode() == null || normalized.getExecutionMode().isBlank()) {
            normalized.setExecutionMode("LOAD");
        }

        PerformanceExecutionResultDto result = executionService.executeSingleStepAndWait(normalized, organizationId, currentUserId);
        // Keep execution result details in payload, but always return 200 for this endpoint.
        return ResponseEntity.ok(result);
    }

    @PostMapping("/scripts/{id}/smoke-test")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceExecutionDto> executeSmokeTest(
            @PathVariable String id) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String currentUserId = currentUser.getId();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizaciÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¾Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Â¦Ãƒâ€šÃ‚Â¡ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€¦Ã‚Â¡ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â³n asignada");
        }
        String organizationId = defaultOrg.getId();
        InitiateExecutionDto request = InitiateExecutionDto.builder()
            .scriptId(id)
            .executionMode("SMOKE")
            .label("Smoke Test")
            .build();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(executionService.initiateExecution(request, organizationId, currentUserId));
    }

    @GetMapping("/scripts/{id}/executions/history")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<ScriptExecutionHistoryDto> getScriptExecutionHistory(
            @PathVariable String id) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(executionService.getExecutionHistory(id, context.organizationId()));
    }

    // Punto 5: detalle de resultados por ejecución
    @GetMapping("/executions/{executionId}/results")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<List<ScriptExecutionHistoryDto.ExecutionResultDetailDto>> getExecutionResultDetails(
            @PathVariable String executionId) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(executionService.getExecutionResultDetails(executionId, context.organizationId()));
    }

    @GetMapping("/scripts/{id}/smoke-test/executions/{executionId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<SmokeTestReportDto> getSmokeTestExecutionReport(
            @PathVariable String id,
            @PathVariable String executionId) {
        AuthenticatedRequestContext context = getAuthenticatedRequestContext();
        return ResponseEntity.ok(executionService.getSmokeTestReport(id, executionId, context.organizationId()));
    }

    @PostMapping("/collections/{id}/execute")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<CollectionExecutionResultDto> executeCollection(
            @PathVariable String id,
            @RequestBody(required = false) InitiateCollectionExecutionDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        InitiateCollectionExecutionDto normalized = request != null ? request : InitiateCollectionExecutionDto.builder().parallel(true).build();
        if (normalized.getParallel() == null) {
            normalized.setParallel(true);
        }
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(executionService.initiateCollectionExecution(id, normalized, organizationId, currentUserId));
    }

    @GetMapping("/executions/{executionId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<ExecutionProgressDto> getExecutionProgress(
            @PathVariable String executionId,
            @RequestParam String organizationId) {
        return ResponseEntity.ok(executionService.getExecutionProgress(executionId, organizationId));
    }

    @DeleteMapping("/executions/{executionId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceExecutionDto> cancelExecution(
            @PathVariable String executionId,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(executionService.cancelExecution(executionId, organizationId, currentUserId));
    }

    @PostMapping("/executions/{executionId}/save")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceExecutionDto> saveExecution(
            @PathVariable String executionId,
            @RequestBody SaveExecutionRequestDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(executionService.saveExecution(executionId, request.getLabel(), organizationId, currentUserId));
    }

    @GetMapping("/executions/{executionId}/summary")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceExecutionDto> getExecutionResults(
            @PathVariable String executionId,
            @RequestParam String organizationId) {
        return ResponseEntity.ok(executionService.getExecutionResults(executionId, organizationId));
    }

    @GetMapping("/executions/{executionId}/compare/{referenceExecutionId}")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<ExecutionComparisonDto> compareExecutions(
            @PathVariable String executionId,
            @PathVariable String referenceExecutionId,
            @RequestParam String organizationId) {
        return ResponseEntity.ok(executionService.compareExecutions(executionId, referenceExecutionId, organizationId));
    }

    @GetMapping("/executions/{executionId}/export/pdf")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<byte[]> exportAsPdf(
            @PathVariable String executionId,
            @RequestParam String organizationId) {
        byte[] pdf = resultsService.exportResultsAsPdf(executionId, organizationId);
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"performance-" + executionId + ".pdf\"")
            .body(pdf);
    }

    @GetMapping("/executions/{executionId}/export/csv")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<byte[]> exportAsCsv(
            @PathVariable String executionId,
            @RequestParam String organizationId) {
        String csv = resultsService.exportResultsAsCsv(executionId, organizationId);
        return ResponseEntity.ok()
            .contentType(MediaType.valueOf("text/csv"))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"performance-" + executionId + ".csv\"")
            .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/executions/{executionId}/export/jmx")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<byte[]> exportAsJmx(
            @PathVariable String executionId,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        byte[] jmx = jmeterExportService.downloadJmxFile(executionId, organizationId, currentUserId);
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_XML)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"performance-" + executionId + ".jmx\"")
            .body(jmx);
    }

    @GetMapping("/scripts/{id}/export/jmx")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_EXPORT)
    public ResponseEntity<byte[]> exportScriptAsJmx(
            @PathVariable String id) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String currentUserId = currentUser.getId();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizaciÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¾Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Â¦Ãƒâ€šÃ‚Â¡ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€¦Ã‚Â¡ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â³n asignada");
        }
        String organizationId = defaultOrg.getId();
        byte[] jmx = jmeterExportService.exportScriptAsJmx(id, organizationId, currentUserId);

        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_XML)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"performance-script-" + id + ".jmx\"")
            .body(jmx);
    }

    @PostMapping("/scripts/{id}/auth")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptAuthDto> setScriptAuth(
            @PathVariable String id,
            @RequestBody PerformanceScriptAuthDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(scriptService.setScriptAuth(id, request, organizationId, currentUserId));
    }

    @GetMapping("/scripts/{id}/auth")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptAuthDto> getScriptAuth(
            @PathVariable String id,
            @RequestParam String organizationId) {
        return ResponseEntity.ok(scriptService.getScriptAuth(id, organizationId));
    }

    @PostMapping("/scripts/{id}/proxy")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptProxyDto> setScriptProxy(
            @PathVariable String id,
            @RequestBody PerformanceScriptProxyDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(scriptService.setScriptProxy(id, request, organizationId, currentUserId));
    }

    @GetMapping("/scripts/{id}/proxy")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptProxyDto> getScriptProxy(
            @PathVariable String id,
            @RequestParam String organizationId) {
        return ResponseEntity.ok(scriptService.getScriptProxy(id, organizationId));
    }
    @PostMapping("/scripts/{id}/http-config")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptHttpConfigDto> setScriptHttpConfig(
            @PathVariable String id,
            @RequestBody PerformanceScriptHttpConfigDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        return ResponseEntity.ok(scriptService.setScriptHttpConfig(id, request, organizationId, currentUserId));
    }

    @GetMapping("/scripts/{id}/http-config")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptHttpConfigDto> getScriptHttpConfig(
            @PathVariable String id,
            @RequestParam String organizationId) {
        return ResponseEntity.ok(scriptService.getScriptHttpConfig(id, organizationId));
    }

    @PostMapping("/steps/{stepId}/auth")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptStepAuthDto> setStepAuth(
            @PathVariable String stepId,
            @RequestBody PerformanceScriptStepAuthDto request,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        PerformanceScriptStep step = stepRepository.findActiveById(stepId)
            .orElseThrow(() -> new ScriptValidationException("Step no encontrado: " + stepId));

        if (!organizationId.equals(step.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, stepId);
        }

        PerformanceScriptStepAuth auth = stepAuthRepository.findByStepId(stepId)
            .orElse(PerformanceScriptStepAuth.builder()
                .id(UUID.randomUUID().toString())
                .stepId(stepId)
                .organizationId(organizationId)
                .build());

        auth.setAuthType(request.getAuthType());
        auth.setHeaderName(request.getHeaderName());
        auth.setPrefix(request.getPrefix());
        auth.setUpdatedBy(currentUserId);

        auth = stepAuthRepository.save(auth);
        return ResponseEntity.ok(PerformanceScriptStepAuthDto.fromEntity(auth));
    }

    @GetMapping("/steps/{stepId}/auth")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<PerformanceScriptStepAuthDto> getStepAuth(
            @PathVariable String stepId,
            @RequestParam String organizationId,
            @RequestParam String currentUserId) {
        PerformanceScriptStep step = stepRepository.findActiveById(stepId)
            .orElseThrow(() -> new ScriptValidationException("Step no encontrado: " + stepId));

        if (!organizationId.equals(step.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, stepId);
        }

        return ResponseEntity.ok(stepAuthRepository.findByStepId(stepId)
            .map(PerformanceScriptStepAuthDto::fromEntity)
            .orElse(null));
    }

    @PostMapping("/scripts/{id}/duplicate")
    @RequirePermission(Permission.PERFORMANCE_SCRIPTS_DUPLICATE)
    public ResponseEntity<PerformanceScriptDto> duplicateScript(
            @PathVariable String id,
            @RequestBody(required = false) CreateScriptDto duplicateRequest) {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organización asignada");
        }

        String organizationId = defaultOrg.getId();
        String currentUserId = currentUser.getId();

        log.info("[PerformanceController] duplicateScript org={} user={} sourceScript={}", organizationId, currentUserId, id);
        PerformanceScriptDto duplicatedScript = scriptService.duplicateScript(id, organizationId, currentUserId, duplicateRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(duplicatedScript);
    }

    private AuthenticatedRequestContext getAuthenticatedRequestContext() {
        com.kraken.models.User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String currentUserId = currentUser.getId();
        Organization defaultOrg = currentUser.getDefaultOrganization();
        if (defaultOrg == null) {
            throw new IllegalArgumentException("Usuario no tiene organizaciÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¾Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã¢â‚¬Â ÃƒÂ¢Ã¢â€šÂ¬Ã¢â€žÂ¢ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Â¦Ãƒâ€šÃ‚Â¡ÃƒÆ’Ã†â€™Ãƒâ€ Ã¢â‚¬â„¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€¦Ã‚Â¡ÃƒÆ’Ã†â€™ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Â³n asignada");
        }
        return new AuthenticatedRequestContext(defaultOrg.getId(), currentUserId);
    }

    private record AuthenticatedRequestContext(String organizationId, String currentUserId) {
    }
}




