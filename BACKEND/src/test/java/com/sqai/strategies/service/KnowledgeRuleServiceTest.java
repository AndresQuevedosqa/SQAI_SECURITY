package com.sqai.strategies.service;

import com.sqai.strategies.dto.CreateKnowledgeRuleRequest;
import com.sqai.strategies.dto.KnowledgeChunkSummary;
import com.sqai.strategies.dto.KnowledgeRuleDTO;
import com.sqai.strategies.dto.KnowledgeRuleListResponse;
import com.sqai.strategies.entity.KnowledgeRule;
import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.repository.KnowledgeRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.sqai.strategies.model.KnowledgeChunk;


class KnowledgeRuleServiceTest {

    @Mock KnowledgeRuleRepository repository;
    @Mock com.sqai.strategies.repository.KnowledgeOrgMappingRepository orgMappingRepository;
    @Mock AnonymizationService anonymizationService;
    @Mock ChunkingService chunkingService;
    @Mock EmbeddingService embeddingService;
    @Mock SupabaseClient supabaseClient;
    @Mock RiskAuditLogService auditLogService;

    KnowledgeRuleService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new KnowledgeRuleService(repository, orgMappingRepository, anonymizationService,
                chunkingService, embeddingService, supabaseClient, auditLogService);
    }

    @Test
    void findAll_returnsList() {
        when(repository.findAll()).thenReturn(Collections.emptyList());
        assertTrue(service.findAll().isEmpty());
    }

    @Test
    void findById_returnsOptional() {
        KnowledgeRule rule = new KnowledgeRule();
        when(repository.findById(1L)).thenReturn(Optional.of(rule));
        assertTrue(service.findById(1L).isPresent());
    }

    @Test
    void save_persistsEntity() {
        KnowledgeRule rule = new KnowledgeRule();
        when(repository.save(rule)).thenReturn(rule);
        assertEquals(rule, service.save(rule));
    }

    @Test
    void deleteById_deletesEntity() {
        doNothing().when(repository).deleteById(1L);
        service.deleteById(1L);
        verify(repository, times(1)).deleteById(1L);
    }

    @Test
    void createRule_pipelineCompleto_retornaDTOConAnonymizationSummary() {
        String rawContent = "El usuario juan.perez@empresa.com accede al módulo de login.";

        CreateKnowledgeRuleRequest request = new CreateKnowledgeRuleRequest();
        request.setOrgId(10L);
        request.setCreatedBy(99L);
        request.setContent(rawContent);

        AnonymizationService.AnonymizationResult anonResult =
            new AnonymizationService.AnonymizationResult("El usuario [EMAIL] accede al módulo de login.", Map.of("EMAIL", 1));
        when(anonymizationService.anonymize(rawContent)).thenReturn(anonResult);
        when(chunkingService.chunkText(anyString(), eq(500), eq(50))).thenReturn(List.of("chunk1"));
        when(embeddingService.embed("chunk1")).thenReturn(new float[1536]);

        KnowledgeRule saved = new KnowledgeRule();
        saved.setId(1L);
        saved.setOrgId(10L);
        saved.setContext("org-10");
        saved.setRule("El usuario [EMAIL] accede al módulo de login.");
        saved.setStatus("ACTIVE");
        saved.setCreatedBy(99L);
        when(repository.save(any(KnowledgeRule.class))).thenReturn(saved);

        doNothing().when(supabaseClient).upsertChunks(anyList());
        when(auditLogService.save(any(RiskAuditLog.class))).thenReturn(new RiskAuditLog());

        KnowledgeRuleDTO dto = service.createRule(request);

        assertEquals(1L, dto.getId());
        assertEquals("ACTIVE", dto.getStatus());
        assertNotNull(dto.getAnonymizationSummary());
        assertEquals(1, dto.getAnonymizationSummary().get("EMAIL"));

        verify(anonymizationService).anonymize(rawContent);
        verify(chunkingService).chunkText(eq("El usuario [EMAIL] accede al módulo de login."), eq(500), eq(50));
        verify(embeddingService).embed("chunk1");
        verify(repository).save(any(KnowledgeRule.class));
        verify(supabaseClient).upsertChunks(argThat(chunks ->
            !chunks.isEmpty() &&
            chunks.stream().allMatch(c ->
                c.getContent() != null && !c.getContent().isBlank() &&
                c.getChunkId() != null && c.getChunkId().startsWith("rule-chunk-") &&
                c.getMetadata() != null && "00000000-0000-0000-0000-000000000010".equals(c.getMetadata().get("orgId"))
            )
        ));
        verify(auditLogService).save(argThat(log ->
            "CREATED".equals(log.getAction()) && "KnowledgeRule".equals(log.getEntityType())
        ));
    }

    @Test
    void editRule_actualizaContenidoYReemplazaChunks() {
        KnowledgeRule existing = new KnowledgeRule();
        existing.setId(5L);
        existing.setOrgId(10L);
        existing.setContext("login-module");
        existing.setRule("Contenido anterior anonimizado");
        existing.setStatus("ACTIVE");
        existing.setCreatedBy(99L);
        existing.setChunkIds("rule-chunk-aaa,rule-chunk-bbb");

        when(repository.findById(5L)).thenReturn(Optional.of(existing));

        String newRaw = "Nuevo contenido con email@empresa.com para editar.";
        AnonymizationService.AnonymizationResult anonResult =
            new AnonymizationService.AnonymizationResult("Nuevo contenido con [EMAIL] para editar.", Map.of("EMAIL", 1));
        when(anonymizationService.anonymize(newRaw)).thenReturn(anonResult);
        when(chunkingService.chunkText(anyString(), eq(500), eq(50))).thenReturn(List.of("nuevo-chunk1"));
        when(embeddingService.embed("nuevo-chunk1")).thenReturn(new float[1536]);
        doNothing().when(supabaseClient).markChunksObsolete(anyList(), anyString());
        doNothing().when(supabaseClient).upsertChunks(anyList());

        KnowledgeRule saved = new KnowledgeRule();
        saved.setId(5L);
        saved.setOrgId(10L);
        saved.setContext("login-module");
        saved.setRule("Nuevo contenido con [EMAIL] para editar.");
        saved.setStatus("ACTIVE");
        saved.setCreatedBy(99L);
        when(repository.save(any(KnowledgeRule.class))).thenReturn(saved);
        when(auditLogService.save(any())).thenReturn(new RiskAuditLog());

        // RN-02: contexto inmutable — title null preserva el existente
        KnowledgeRuleDTO dto = service.editRule(5L, newRaw, null);

        assertEquals("ACTIVE", dto.getStatus());
        assertEquals(1, dto.getAnonymizationSummary().get("EMAIL"));

        verify(supabaseClient).markChunksObsolete(
            argThat(ids -> ids.size() == 2 && ids.contains("rule-chunk-aaa") && ids.contains("rule-chunk-bbb")),
            eq("00000000-0000-0000-0000-000000000010")
        );
        verify(supabaseClient).upsertChunks(argThat(chunks ->
            !chunks.isEmpty() &&
            chunks.stream().allMatch(c ->
                c.getContent() != null && !c.getContent().isBlank() &&
                c.getChunkId() != null && c.getChunkId().startsWith("rule-chunk-") &&
                c.getMetadata() != null && "00000000-0000-0000-0000-000000000010".equals(c.getMetadata().get("orgId"))
            )
        ));
        verify(auditLogService).save(argThat(log -> "UPDATED".equals(log.getAction())));
        verify(repository, never()).deleteById(anyLong());
    }

    @Test
    void deleteRule_setaObsoleto_noEliminaDeBaseDeDatos() {
        KnowledgeRule existing = new KnowledgeRule();
        existing.setId(7L);
        existing.setOrgId(10L);
        existing.setContext("payment-module");
        existing.setStatus("ACTIVE");
        existing.setCreatedBy(99L);
        existing.setChunkIds("rule-chunk-ccc");

        when(repository.findById(7L)).thenReturn(Optional.of(existing));
        doNothing().when(supabaseClient).markChunksObsolete(anyList(), anyString());

        KnowledgeRule saved = new KnowledgeRule();
        saved.setId(7L);
        saved.setOrgId(10L);
        saved.setStatus("OBSOLETE");
        saved.setCreatedBy(99L);
        when(repository.save(any(KnowledgeRule.class))).thenReturn(saved);
        when(auditLogService.save(any())).thenReturn(new RiskAuditLog());

        service.deleteRule(7L);

        verify(repository, never()).deleteById(anyLong());
        verify(repository).save(argThat(r -> "OBSOLETE".equals(r.getStatus())));
        verify(supabaseClient).markChunksObsolete(
            argThat(ids -> ids.contains("rule-chunk-ccc")),
            eq("00000000-0000-0000-0000-000000000010")
        );
        verify(auditLogService).save(argThat(log -> "DELETED".equals(log.getAction())));
    }

    @Test
    void listRules_retornaReglasDeTodasLosUsuarios_sinFiltrarPorCreatedBy() {
        // DA-02: ANALISTA ve reglas de todos los usuarios (no solo las propias)
        KnowledgeRule r1 = new KnowledgeRule(); r1.setId(1L); r1.setCreatedBy(10L);
        KnowledgeRule r2 = new KnowledgeRule(); r2.setId(2L); r2.setCreatedBy(99L);
        Pageable pageable = PageRequest.of(0, 10);
        Page<KnowledgeRule> page = new PageImpl<>(List.of(r1, r2), pageable, 2);

        when(repository.findByFilters(eq(5L), isNull(), isNull(), isNull(), isNull(), eq(pageable)))
            .thenReturn(page);

        KnowledgeRuleListResponse result = service.listRules(5L, null, null, null, null, pageable);

        assertEquals(2, result.getTotal());
        assertTrue(result.getItems().stream().anyMatch(dto -> dto.getId().equals(1L)));
        assertTrue(result.getItems().stream().anyMatch(dto -> dto.getId().equals(2L)));

        verify(repository).findByFilters(eq(5L), isNull(), isNull(), isNull(), isNull(), eq(pageable));
    }

    @Test
    void adminView_noExponeEmbeddingYTruncaA500Chars() {
        com.sqai.strategies.model.KnowledgeChunk chunk1 = new com.sqai.strategies.model.KnowledgeChunk(
            "chunk-001", "Contenido corto", null, Map.of());
        com.sqai.strategies.model.KnowledgeChunk chunk2 = new com.sqai.strategies.model.KnowledgeChunk(
            "chunk-002", "x".repeat(800), new float[1536], Map.of());

        when(supabaseClient.listChunksByOrg("10", 5)).thenReturn(List.of(chunk1, chunk2));

        List<KnowledgeChunkSummary> summaries = service.adminView("10", 5);

        assertEquals(2, summaries.size());

        KnowledgeChunkSummary s1 = summaries.get(0);
        assertEquals("chunk-001", s1.getChunkId());
        assertEquals("Contenido corto", s1.getSourceSummary());

        KnowledgeChunkSummary s2 = summaries.get(1);
        assertEquals("chunk-002", s2.getChunkId());
        assertEquals(500, s2.getSourceSummary().length());
        assertFalse(java.util.Arrays.stream(KnowledgeChunkSummary.class.getDeclaredFields())
            .anyMatch(f -> f.getName().equals("embedding")));
    }
}
