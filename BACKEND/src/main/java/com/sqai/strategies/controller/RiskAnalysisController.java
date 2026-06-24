package com.sqai.strategies.controller;

import com.kraken.annotations.RequirePermission;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.utilities.SecurityUtils;
import com.sqai.strategies.dto.*;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.entity.SuggestedCase;
import com.sqai.strategies.exception.RiskDomainException;
import com.sqai.strategies.service.KnowledgeRuleService;
import com.sqai.strategies.service.RiskAnalysisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

import static com.kraken.enums.Permission.*;

@Tag(name = "Risk Analysis", description = "Análisis de riesgo automático con IA — FEAT-10 (§3.2–§3.5)")
@RestController
@RequestMapping("/api/v1/risk-analysis")
public class RiskAnalysisController {

    private final RiskAnalysisService service;
    private final KnowledgeRuleService knowledgeRuleService;
    private final SecurityUtils securityUtils;

    public RiskAnalysisController(RiskAnalysisService service,
                                  KnowledgeRuleService knowledgeRuleService,
                                  SecurityUtils securityUtils) {
        this.service = service;
        this.knowledgeRuleService = knowledgeRuleService;
        this.securityUtils = securityUtils;
    }

    /** Resuelve el FEAT-10 Long orgId desde el JWT del usuario autenticado.
     *  SUPERADMIN (crossOrgAccess=true) puede usar el orgId que envíe el cliente. */
    private Long resolveOrgId(Long clientOrgId) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isSuperAdmin = auth != null
            && auth.getDetails() instanceof SecurityUtils.AuthenticatedUserContext ctx
            && ctx.isCrossOrgAccess();
        if (isSuperAdmin) return clientOrgId;

        try {
            User user = securityUtils.getCurrentAuthenticatedUser();
            Organization org = user.getDefaultOrganization();
            if (org != null) {
                return knowledgeRuleService.resolveOrgId(org.getId());
            }
        } catch (Exception ignored) {}
        return clientOrgId;
    }

    @Operation(summary = "Iniciar análisis de riesgo",
               description = "Recibe documentos multipart, los parsea/anonimiza y lanza el pipeline async contra N8N+OpenAI. Retorna 202 con pollUrl. Requiere RISK_ANALYSIS_EXECUTE.")
    @ApiResponses({
        @ApiResponse(responseCode = "202", description = "Análisis iniciado — status EN_PROGRESO"),
        @ApiResponse(responseCode = "400", description = "Sin archivos válidos (CA-05)"),
        @ApiResponse(responseCode = "503", description = "Cola de análisis llena (ANALYSIS_QUEUE_FULL)")
    })
    @PostMapping(consumes = "multipart/form-data")
    @RequirePermission(RISK_ANALYSIS_EXECUTE)
    public ResponseEntity<SubmitAnalysisResponse> submit(
            @RequestParam Long orgId,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long moduleId,
            @RequestParam(required = false) String context,
            @RequestParam Long createdBy,
            @RequestPart("files") List<MultipartFile> files) throws IOException {

        List<FileInput> fileInputs = new java.util.ArrayList<>();
        for (MultipartFile f : files) {
            fileInputs.add(new FileInput(f.getOriginalFilename(), f.getBytes()));
        }

        Long resolvedOrgId = resolveOrgId(orgId);
        String ctx = context != null ? context : buildContext(resolvedOrgId, clientId, productId, moduleId);
        RiskAnalysis saved = service.submitAnalysis(resolvedOrgId, clientId, productId, moduleId,
                ctx, createdBy, fileInputs);

        String pollUrl = "/api/v1/risk-analysis/" + saved.getId();
        SubmitAnalysisResponse response = new SubmitAnalysisResponse(
                saved.getId(),
                saved.getStatus(),
                saved.getCreatedAt(),
                saved.getCreatedAt().plusHours(2),
                pollUrl);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @Operation(summary = "Obtener estado de análisis",
               description = "Shape de respuesta varía por status: EN_PROGRESO (pollUrl), FALLIDO (errorMessage), terminales (globalScore, knowledgeAlert). Requiere RISK_ANALYSIS_READ.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Estado actual del análisis"),
        @ApiResponse(responseCode = "404", description = "Análisis no encontrado")
    })
    @GetMapping("/{analysisId}")
    @RequirePermission(RISK_ANALYSIS_READ)
    public ResponseEntity<AnalysisStatusResponse> getById(@PathVariable Long analysisId) {
        RiskAnalysis analysis = service.findById(analysisId)
                .orElseThrow(() -> new RiskDomainException("ANALYSIS_NOT_FOUND", HttpStatus.NOT_FOUND,
                    "Análisis no encontrado: " + analysisId));
        return ResponseEntity.ok(toStatusResponse(analysis));
    }

    @Operation(summary = "Historial de análisis paginado",
               description = "Lista análisis de la organización, ordenados por createdAt DESC. Filtrable por status. Requiere RISK_ANALYSIS_READ.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Lista paginada de análisis")
    })
    @GetMapping
    @RequirePermission(RISK_ANALYSIS_READ)
    public ResponseEntity<AnalysisHistorialResponse> list(
            @RequestParam Long orgId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Page<RiskAnalysis> pageResult = service.listAnalyses(orgId, status,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));

        List<AnalysisStatusResponse> items = pageResult.getContent().stream()
                .map(this::toStatusResponse)
                .toList();

        return ResponseEntity.ok(new AnalysisHistorialResponse(
                items, pageResult.getTotalElements(), page, size));
    }

    @Operation(summary = "Aceptar o rechazar análisis",
               description = "ACCEPT → ACEPTADO (opcionalmente genera knowledge chunk). REJECT → RECHAZADO. Acción inválida → 400. Requiere RISK_ANALYSIS_VALIDATE.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Estado actualizado"),
        @ApiResponse(responseCode = "400", description = "INVALID_ACTION — acción fuera de ACCEPT|REJECT"),
        @ApiResponse(responseCode = "404", description = "ANALYSIS_NOT_FOUND"),
        @ApiResponse(responseCode = "409", description = "ANALYSIS_NOT_IN_VALID_STATE — análisis no está en GENERADO")
    })
    @PatchMapping("/{analysisId}/status")
    @RequirePermission(RISK_ANALYSIS_VALIDATE)
    public ResponseEntity<StatusUpdateResponse> updateStatus(
            @PathVariable Long analysisId,
            @Valid @RequestBody StatusActionRequest request) {

        RiskAnalysis updated;
        if ("ACCEPT".equals(request.getAction())) {
            updated = service.accept(analysisId, request.isNewKnowledgeWorthy());
        } else {
            updated = service.reject(analysisId);
        }

        return ResponseEntity.ok(new StatusUpdateResponse(
                updated.getId(), updated.getStatus(), LocalDateTime.now()));
    }

    @Operation(summary = "Reintentar análisis fallido",
               description = "Solo aplicable a status FALLIDO. Crea nuevo análisis y lanza pipeline async. Requiere RISK_ANALYSIS_EXECUTE.")
    @ApiResponses({
        @ApiResponse(responseCode = "202", description = "Reintento iniciado"),
        @ApiResponse(responseCode = "400", description = "Análisis no está en estado FALLIDO"),
        @ApiResponse(responseCode = "503", description = "Cola llena (ANALYSIS_QUEUE_FULL)")
    })
    @PostMapping("/{analysisId}/retry")
    @RequirePermission(RISK_ANALYSIS_EXECUTE)
    public ResponseEntity<RetryResponse> retry(@PathVariable Long analysisId) {
        RiskAnalysis newAnalysis = service.retry(analysisId);
        String pollUrl = "/api/v1/risk-analysis/" + newAnalysis.getId();
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new RetryResponse(
                newAnalysis.getId(), analysisId,
                newAnalysis.getStatus(), newAnalysis.getCreatedAt(), pollUrl));
    }

    @Operation(summary = "Recalcular análisis",
               description = "Aplica a cualquier estado terminal. Marca el análisis anterior como RECALCULADO y lanza nuevo pipeline async. Requiere RISK_ANALYSIS_EXECUTE.")
    @ApiResponses({
        @ApiResponse(responseCode = "202", description = "Recálculo iniciado"),
        @ApiResponse(responseCode = "503", description = "Cola llena (ANALYSIS_QUEUE_FULL)")
    })
    @PostMapping("/{analysisId}/recalculate")
    @RequirePermission(RISK_ANALYSIS_EXECUTE)
    public ResponseEntity<RecalculateResponse> recalculate(@PathVariable Long analysisId) {
        RiskAnalysis newAnalysis = service.recalculate(analysisId);
        String pollUrl = "/api/v1/risk-analysis/" + newAnalysis.getId();
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new RecalculateResponse(
                newAnalysis.getId(), analysisId, "RECALCULADO",
                newAnalysis.getStatus(), pollUrl));
    }

    @Operation(summary = "Editar o descartar ítem de riesgo",
               description = "EDIT → actualiza campos del riesgo. DISCARD → marca como RECHAZADO (permanente). Requiere RISK_ITEMS_EDIT.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Riesgo actualizado"),
        @ApiResponse(responseCode = "400", description = "Acción inválida (debe ser EDIT o DISCARD)"),
        @ApiResponse(responseCode = "404", description = "Riesgo no encontrado")
    })
    @PatchMapping("/{analysisId}/risks/{riskId}")
    @RequirePermission(RISK_ITEMS_EDIT)
    public ResponseEntity<RiskActionResponse> updateRisk(
            @PathVariable Long analysisId,
            @PathVariable Long riskId,
            @Valid @RequestBody RiskActionRequest request) {

        RiskItem updated;
        if ("EDIT".equals(request.getAction())) {
            EditRiskDTO dto = new EditRiskDTO();
            dto.setName(request.getName());
            dto.setDescription(request.getDescription());
            dto.setImpact(request.getImpact());
            dto.setMissingScenario(request.getMissingScenario());
            dto.setCategories(request.getCategories());
            dto.setLevel(request.getLevel());
            dto.setUpdatedBy(request.getUpdatedBy());
            updated = service.editRisk(riskId, dto);
        } else {
            updated = service.discardRisk(riskId);
        }

        return ResponseEntity.ok(new RiskActionResponse(
                updated.getId(), updated.getStatus(),
                updated.getUpdatedBy(), updated.getUpdatedAt()));
    }

    @Operation(summary = "Aprobar o rechazar caso sugerido",
               description = "APPROVE → valida GOV-07 (aprobador ≠ creador del análisis), crea TestCase e incorpora. REJECT → RECHAZADO. Requiere SUGGESTED_CASES_VALIDATE.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Caso actualizado"),
        @ApiResponse(responseCode = "400", description = "INVALID_ACTION — acción fuera de APPROVE|REJECT"),
        @ApiResponse(responseCode = "403", description = "SELF_APPROVAL_NOT_ALLOWED — GOV-07 mismo usuario"),
        @ApiResponse(responseCode = "404", description = "CASE_NOT_FOUND"),
        @ApiResponse(responseCode = "409", description = "CASE_ALREADY_PROCESSED — caso ya aprobado o rechazado")
    })
    @PatchMapping("/{analysisId}/cases/{caseId}")
    @RequirePermission(SUGGESTED_CASES_VALIDATE)
    public ResponseEntity<CaseActionResponse> updateCase(
            @PathVariable Long analysisId,
            @PathVariable Long caseId,
            @Valid @RequestBody CaseActionRequest request) {

        SuggestedCase updated;
        if ("APPROVE".equals(request.getAction())) {
            updated = service.approveCase(caseId, request.getApproverId());
        } else {
            updated = service.rejectCase(caseId);
        }

        return ResponseEntity.ok(new CaseActionResponse(
                updated.getId(), updated.getStatus(),
                updated.getApprovedBy(), updated.getApprovedAt()));
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    private AnalysisStatusResponse toStatusResponse(RiskAnalysis a) {
        AnalysisStatusResponse r = new AnalysisStatusResponse();
        r.setAnalysisId(a.getId());
        r.setStatus(a.getStatus());

        if ("EN_PROGRESO".equals(a.getStatus())) {
            r.setStartedAt(a.getCreatedAt());
            r.setTimeoutAt(a.getCreatedAt() != null ? a.getCreatedAt().plusHours(2) : null);
            r.setPollUrl("/api/v1/risk-analysis/" + a.getId());
        } else if ("FALLIDO".equals(a.getStatus())) {
            r.setStartedAt(a.getCreatedAt());
            r.setErrorMessage(a.getErrorMessage());
        } else {
            r.setGlobalScore(a.getGlobalScore());
            r.setKnowledgeAlert(a.getKnowledgeAlert());
            r.setRisks(service.findRisksByAnalysisId(a.getId()));
            r.setSuggestedCases(service.findCasesByAnalysisId(a.getId()));
        }
        return r;
    }

    private String buildContext(Long orgId, Long clientId, Long productId, Long moduleId) {
        if (moduleId != null) return "module-" + moduleId;
        if (productId != null) return "product-" + productId;
        if (clientId != null) return "client-" + clientId;
        return "org-" + orgId;
    }
}
