package com.sqai.strategies.controller;

import com.kraken.annotations.RequirePermission;
import com.kraken.enums.Permission;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.utilities.SecurityUtils;
import com.sqai.strategies.dto.CreateKnowledgeRuleRequest;
import com.sqai.strategies.dto.DeleteRuleResponse;
import com.sqai.strategies.dto.EditKnowledgeRuleRequest;
import com.sqai.strategies.dto.KnowledgeChunkSummary;
import com.sqai.strategies.dto.KnowledgeRuleDTO;
import com.sqai.strategies.dto.KnowledgeRuleListResponse;
import com.sqai.strategies.service.KnowledgeRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "Knowledge Base", description = "Gestión de reglas de conocimiento FEAT-10 (§3.1)")
@RestController
@RequestMapping("/api/v1/knowledge-base")
public class KnowledgeRuleController {

    private final KnowledgeRuleService service;
    private final SecurityUtils securityUtils;

    public KnowledgeRuleController(KnowledgeRuleService service, SecurityUtils securityUtils) {
        this.service = service;
        this.securityUtils = securityUtils;
    }

    @Operation(summary = "Crear regla de conocimiento",
               description = "Anonimiza el contenido, genera chunks/embeddings y persiste en MySQL + Supabase. Requiere KNOWLEDGE_RULES_CREATE.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Regla creada con contenido anonimizado"),
        @ApiResponse(responseCode = "400", description = "Validación fallida (content < 30 chars)"),
        @ApiResponse(responseCode = "403", description = "Sin permiso KNOWLEDGE_RULES_CREATE")
    })
    @PostMapping("/rules")
    @RequirePermission(Permission.KNOWLEDGE_RULES_CREATE)
    public ResponseEntity<KnowledgeRuleDTO> createRule(
            @Valid @RequestBody CreateKnowledgeRuleRequest request) {
        KnowledgeRuleDTO dto = service.createRule(request);
        return ResponseEntity.status(201).body(dto);
    }

    @Operation(summary = "Listar reglas de conocimiento",
               description = "Paginado con filtros opcionales por orgId, clientId, productId, moduleId, status. Requiere KNOWLEDGE_RULES_READ.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Lista paginada de reglas"),
        @ApiResponse(responseCode = "403", description = "Sin permiso KNOWLEDGE_RULES_READ")
    })
    @GetMapping("/rules")
    @RequirePermission(Permission.KNOWLEDGE_RULES_READ)
    public ResponseEntity<KnowledgeRuleListResponse> listRules(
            @Parameter(description = "ID de la organización", required = true) @RequestParam Long orgId,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long moduleId,
            @RequestParam(required = false, defaultValue = "ACTIVE") String status,
            @Parameter(description = "ID FEAT-10 del usuario solicitante (requerido para aislamiento de organización en roles no-SUPERADMIN)")
            @RequestParam(required = false) Long createdBy,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {

        if (size > 100) size = 100;
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        KnowledgeRuleListResponse response = service.listRules(orgId, clientId, productId,
                                                               moduleId, status, pageable);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Editar regla de conocimiento",
               description = "Re-anonimiza el contenido, marca chunks anteriores como OBSOLETE y genera nuevos. Requiere KNOWLEDGE_RULES_EDIT.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Regla actualizada"),
        @ApiResponse(responseCode = "404", description = "Regla no encontrada"),
        @ApiResponse(responseCode = "403", description = "Sin permiso KNOWLEDGE_RULES_EDIT")
    })
    @PatchMapping("/rules/{ruleId}")
    @RequirePermission(Permission.KNOWLEDGE_RULES_EDIT)
    public ResponseEntity<KnowledgeRuleDTO> editRule(
            @PathVariable Long ruleId,
            @Valid @RequestBody EditKnowledgeRuleRequest request) {
        KnowledgeRuleDTO dto = service.editRule(ruleId, request.getContent(), request.getTitle());
        return ResponseEntity.ok(dto);
    }

    @Operation(summary = "Eliminar regla de conocimiento (lógico)",
               description = "Marca la regla como OBSOLETE y sus chunks asociados en Supabase. No elimina datos físicamente. Requiere KNOWLEDGE_RULES_DELETE.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Regla marcada como OBSOLETE"),
        @ApiResponse(responseCode = "404", description = "Regla no encontrada"),
        @ApiResponse(responseCode = "403", description = "Sin permiso KNOWLEDGE_RULES_DELETE")
    })
    @DeleteMapping("/rules/{ruleId}")
    @RequirePermission(Permission.KNOWLEDGE_RULES_DELETE)
    public ResponseEntity<DeleteRuleResponse> deleteRule(@PathVariable Long ruleId) {
        DeleteRuleResponse response = service.deleteRule(ruleId);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Vista administrativa de chunks",
               description = "Devuelve resumen de chunks de conocimiento por org (≤500 chars, sin embeddings). Requiere KNOWLEDGE_BASE_ADMIN_READ.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Lista de resúmenes de chunks"),
        @ApiResponse(responseCode = "403", description = "Sin permiso KNOWLEDGE_BASE_ADMIN_READ")
    })
    @GetMapping("/admin")
    @RequirePermission(Permission.KNOWLEDGE_BASE_ADMIN_READ)
    public ResponseEntity<List<KnowledgeChunkSummary>> adminView(
            @RequestParam String orgId,
            @RequestParam(required = false, defaultValue = "100") int size) {
        List<KnowledgeChunkSummary> chunks = service.adminView(orgId, size);
        return ResponseEntity.ok(chunks);
    }

    @Operation(summary = "Resolver orgId FEAT-10 del usuario actual",
               description = "Devuelve el Long orgId estable para la organización Kraken del usuario autenticado. " +
                             "Si la organización no tiene un orgId aún, se le asigna uno automáticamente. " +
                             "Requiere KNOWLEDGE_RULES_READ.")
    @GetMapping("/my-org-id")
    @RequirePermission(Permission.KNOWLEDGE_RULES_READ)
    public ResponseEntity<Map<String, Long>> getMyOrgId() {
        User user = securityUtils.getCurrentAuthenticatedUser();
        Organization org = user.getDefaultOrganization();
        if (org == null) {
            throw new AccessDeniedException("El usuario no tiene una organización predeterminada");
        }
        Long orgId = service.resolveOrgId(org.getId());
        return ResponseEntity.ok(Map.of("orgId", orgId));
    }
}
