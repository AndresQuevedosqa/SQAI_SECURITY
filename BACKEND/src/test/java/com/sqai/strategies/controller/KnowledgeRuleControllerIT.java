package com.sqai.strategies.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.KrakenHydraApplication;
import com.kraken.services.v1.AclService;
import com.sqai.strategies.entity.KnowledgeRule;
import com.sqai.strategies.repository.KnowledgeRuleRepository;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * B-34: Tests de integración del KnowledgeRuleController — MockMvc contra contexto Spring real + MySQL.
 *
 * Comportamiento verificado:
 * - POST /rules → 201 + KnowledgeRuleDTO con content anonimizado + audit CREATED en BD
 * - GET /rules?orgId=1 → 200 + estructura KnowledgeRuleListResponse
 * - PATCH /rules/{id} → 200 + campos actualizados + audit UPDATED en BD
 * - DELETE /rules/{id} → 200 + {ruleId, status=OBSOLETE, deletedAt} + audit DELETED en BD
 * - POST /rules con content < 30 chars → 400 VALIDATION_ERROR
 * - GET /rules/{id inexistente} → no aplica (endpoint no existe en spec §3.1)
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc(addFilters = false)
class KnowledgeRuleControllerIT {

    @Autowired private MockMvc mockMvc;
    @Autowired private KnowledgeRuleRepository ruleRepository;
    @Autowired private RiskAuditLogRepository auditLogRepository;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private AclService aclService;

    private final List<Long> rulesToDelete = new ArrayList<>();

    @BeforeEach
    void setUp() {
        rulesToDelete.clear();
        when(aclService.hasAnyPermission(any())).thenReturn(true);
        when(aclService.hasAllPermissions(any())).thenReturn(true);
    }

    @AfterEach
    void cleanup() {
        rulesToDelete.forEach(id -> {
            auditLogRepository.findAll().stream()
                .filter(l -> id.equals(l.getEntityId()) && "KnowledgeRule".equals(l.getEntityType()))
                .forEach(l -> auditLogRepository.deleteById(l.getId()));
            ruleRepository.deleteById(id);
        });
    }

    @Test
    void postRules_b34_creaReglaYDevuelve201() throws Exception {
        String body = """
                {
                  "orgId": 1,
                  "title": "Regla de autenticación B-34",
                  "content": "Todo acceso a datos financieros requiere autenticación multifactor de segundo nivel",
                  "createdBy": 1
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/v1/knowledge-base/rules")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.content").isString())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.accessLevel").value("ORGANIZATION"))
                .andExpect(jsonPath("$.createdBy").value(1))
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        Long id = objectMapper.readTree(responseBody).get("id").asLong();
        rulesToDelete.add(id);

        // Audit CREATED persistido en BD
        boolean auditExists = auditLogRepository.findAll().stream()
                .anyMatch(l -> "CREATED".equals(l.getAction())
                           && "KnowledgeRule".equals(l.getEntityType())
                           && id.equals(l.getEntityId()));
        assertTrue(auditExists, "Debe existir audit log CREATED en MySQL");

        System.out.println("[B-34 IT] POST /rules → 201, ruleId=" + id);
    }

    @Test
    void postRules_b34_contentMenor30Chars_devuelve400() throws Exception {
        String body = """
                {
                  "orgId": 1,
                  "content": "muy corto",
                  "createdBy": 1
                }
                """;

        mockMvc.perform(post("/api/v1/knowledge-base/rules")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        System.out.println("[B-34 IT] POST /rules con content < 30 chars → 400 VALIDATION_ERROR");
    }

    @Test
    void getRules_b34_listaConFiltroOrgId_devuelve200() throws Exception {
        // Crear una regla directamente en BD para que el listado la encuentre
        KnowledgeRule rule = buildRule("Regla listado B-34 " +
                "con contenido suficiente para pasar el mínimo de treinta caracteres requeridos");
        KnowledgeRule saved = ruleRepository.save(rule);
        rulesToDelete.add(saved.getId());

        mockMvc.perform(get("/api/v1/knowledge-base/rules")
                .param("orgId", "1")
                .param("status", "ACTIVE")
                .param("createdBy", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").isNumber())
                .andExpect(jsonPath("$.activeCount").isNumber())
                .andExpect(jsonPath("$.accessLevelBreakdown").exists());

        System.out.println("[B-34 IT] GET /rules?orgId=1 → 200 con estructura paginada");
    }

    @Test
    void patchRule_b34_actualizaContenidoYAudita() throws Exception {
        // Crear regla directamente en BD
        KnowledgeRule rule = buildRule("Contenido original de la regla que tiene más de treinta caracteres para cumplir constraint");
        KnowledgeRule saved = ruleRepository.save(rule);
        rulesToDelete.add(saved.getId());

        String body = """
                {
                  "title": "Título editado B-34",
                  "content": "Contenido actualizado para la regla editada con el mínimo requerido de caracteres"
                }
                """;

        mockMvc.perform(patch("/api/v1/knowledge-base/rules/" + saved.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.title").value("Título editado B-34"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Audit UPDATED en BD
        boolean auditExists = auditLogRepository.findAll().stream()
                .anyMatch(l -> "UPDATED".equals(l.getAction())
                           && "KnowledgeRule".equals(l.getEntityType())
                           && saved.getId().equals(l.getEntityId()));
        assertTrue(auditExists, "Debe existir audit log UPDATED en MySQL");

        System.out.println("[B-34 IT] PATCH /rules/" + saved.getId() + " → 200 + audit UPDATED");
    }

    @Test
    void deleteRule_b34_marcaObsoleteYAudita() throws Exception {
        KnowledgeRule rule = buildRule("Regla a eliminar con contenido de más de treinta caracteres para cumplir restricción");
        KnowledgeRule saved = ruleRepository.save(rule);
        rulesToDelete.add(saved.getId());

        mockMvc.perform(delete("/api/v1/knowledge-base/rules/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruleId").value(saved.getId()))
                .andExpect(jsonPath("$.status").value("OBSOLETE"))
                .andExpect(jsonPath("$.deletedAt").exists());

        // BD: status OBSOLETE
        KnowledgeRule fromDb = ruleRepository.findById(saved.getId()).orElseThrow();
        assertEquals("OBSOLETE", fromDb.getStatus(),
                "El status OBSOLETE debe persistir en MySQL");

        // Audit DELETED en BD
        boolean auditExists = auditLogRepository.findAll().stream()
                .anyMatch(l -> "DELETED".equals(l.getAction())
                           && "KnowledgeRule".equals(l.getEntityType())
                           && saved.getId().equals(l.getEntityId()));
        assertTrue(auditExists, "Debe existir audit log DELETED en MySQL");

        System.out.println("[B-34 IT] DELETE /rules/" + saved.getId() + " → 200 OBSOLETE + audit DELETED");
    }

    @Test
    void patchRule_b34_notFound_devuelve404() throws Exception {
        String body = """
                {
                  "content": "Contenido de prueba que supera el mínimo de treinta caracteres requeridos"
                }
                """;

        mockMvc.perform(patch("/api/v1/knowledge-base/rules/999999")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RULE_NOT_FOUND"));

        System.out.println("[B-34 IT] PATCH /rules/999999 → 404 RULE_NOT_FOUND");
    }

    @Test
    void deleteRule_b34_notFound_devuelve404() throws Exception {
        mockMvc.perform(delete("/api/v1/knowledge-base/rules/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RULE_NOT_FOUND"));

        System.out.println("[B-34 IT] DELETE /rules/999999 → 404 RULE_NOT_FOUND");
    }

    // --- helper ---

    private KnowledgeRule buildRule(String content) {
        KnowledgeRule r = new KnowledgeRule();
        r.setOrgId(1L);
        r.setContext("org-1");
        r.setRule(content);
        r.setStatus("ACTIVE");
        r.setCreatedBy(1L);
        r.setCreatedAt(LocalDateTime.now());
        return r;
    }
}
