package com.sqai.strategies.service;

import com.kraken.models.TestCase;
import com.sqai.strategies.dto.EditRiskDTO;
import com.sqai.strategies.dto.FileInput;
import com.sqai.strategies.dto.N8NPayload;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.entity.SuggestedCase;
import com.sqai.strategies.exception.ServiceBusyException;
import com.sqai.strategies.repository.KnowledgeRuleRepository;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import com.sqai.strategies.repository.RiskItemRepository;
import com.sqai.strategies.repository.SuggestedCaseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.sqai.strategies.model.KnowledgeChunk;


class RiskAnalysisServiceTest {

    @Mock RiskAnalysisRepository repository;
    @Mock N8NOrchestrationService n8nOrchestrationService;
    @Mock FileParsingService fileParsingService;
    @Mock AnonymizationService anonymizationService;
    @Mock ThreadPoolTaskExecutor riskAnalysisExecutor;
    @Mock ChunkingService chunkingService;
    @Mock EmbeddingService embeddingService;
    @Mock SupabaseClient supabaseService;
    @Mock RiskAuditLogService riskAuditLogService;
    @Mock RiskItemRepository riskItemRepository;
    @Mock SuggestedCaseRepository suggestedCaseRepository;
    @Mock KnowledgeRuleRepository knowledgeRuleRepository;
    @Mock DeduplicationService deduplicationService;
    @Mock RiskAnalysisNotificationService riskAnalysisNotificationService;
    @Mock RiskTestCaseService riskTestCaseService;

    RiskAnalysisService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        // deduplicateByTitle devuelve la lista de entrada por defecto para no romper la iteración
        when(deduplicationService.deduplicateByTitle(any(), any(), any()))
            .thenAnswer(inv -> inv.getArgument(0));
        service = new RiskAnalysisService(
            repository, n8nOrchestrationService,
            fileParsingService, anonymizationService, riskAnalysisExecutor,
            chunkingService, embeddingService, supabaseService, riskAuditLogService,
            riskItemRepository, suggestedCaseRepository,
            knowledgeRuleRepository, deduplicationService,
            riskAnalysisNotificationService, riskTestCaseService);
    }

    // ── B-30: accept/reject ───────────────────────────────────────────────────

    @Test
    void accept_analysisWithNewKnowledgeWorthy_upsertsChunkAndAudits() {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(100L);
        analysis.setOrgId(200L);
        analysis.setClientId(300L);
        analysis.setProductId(400L);
        analysis.setModuleId(500L);
        analysis.setCreatedBy(999L);
        analysis.setStatus("GENERADO");
        analysis.setInputDocuments("[\"contenido relevante\"]");

        when(repository.findById(100L)).thenReturn(Optional.of(analysis));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(embeddingService.embed(anyString())).thenReturn(new float[1536]);

        RiskAnalysis result = service.accept(100L, true);

        assertEquals("ACEPTADO", result.getStatus());
        verify(repository).save(argThat(a -> a.getStatus().equals("ACEPTADO")));

        // Chunk en Supabase: contenido exacto, source_type, chunkId prefijado, orgId UUID, embedding presente
        verify(supabaseService).upsertChunks(argThat(list ->
            !list.isEmpty() &&
            "contenido relevante".equals(list.get(0).getContent()) &&
            "PREVIOUS_ANALYSIS".equals(list.get(0).getMetadata().get("source_type")) &&
            list.get(0).getChunkId() != null && list.get(0).getChunkId().startsWith("analysis-100-chunk-") &&
            "00000000-0000-0000-0000-000000000200".equals(list.get(0).getMetadata().get("orgId")) &&
            list.get(0).getEmbedding() != null && list.get(0).getEmbedding().length == 1536
        ));

        verify(riskAuditLogService).save(argThat(log ->
            log.getOrgId().equals(200L)
            && "ACCEPTED".equals(log.getAction())
            && "RiskAnalysis".equals(log.getEntityType())
            && log.getEntityId().equals(100L)
            && log.getCreatedBy().equals(999L)
        ));
    }

    @Test
    void accept_analysisWithoutKnowledgeWorthy_onlyAuditsAndPersists() {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(101L);
        analysis.setOrgId(201L);
        analysis.setCreatedBy(998L);
        analysis.setStatus("GENERADO");
        analysis.setInputDocuments("[\"irrelevante\"]");

        when(repository.findById(101L)).thenReturn(Optional.of(analysis));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RiskAnalysis result = service.accept(101L, false);

        assertEquals("ACEPTADO", result.getStatus());
        verify(repository).save(argThat(a -> a.getStatus().equals("ACEPTADO")));
        verify(supabaseService, never()).upsertChunks(any());
        verify(riskAuditLogService).save(argThat(log ->
            log.getOrgId().equals(201L)
            && "ACCEPTED".equals(log.getAction())
            && "RiskAnalysis".equals(log.getEntityType())
            && log.getEntityId().equals(101L)
            && log.getCreatedBy().equals(998L)
        ));
    }

    @Test
    void reject_analysis_updatesStatusAndAudits() {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(102L);
        analysis.setOrgId(202L);
        analysis.setCreatedBy(997L);
        analysis.setStatus("GENERADO");

        when(repository.findById(102L)).thenReturn(Optional.of(analysis));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RiskAnalysis result = service.reject(102L);

        assertEquals("RECHAZADO", result.getStatus());
        verify(repository).save(argThat(a -> a.getStatus().equals("RECHAZADO")));
        verify(supabaseService, never()).upsertChunks(any());
        verify(riskAuditLogService).save(argThat(log ->
            log.getOrgId().equals(202L)
            && "REJECTED".equals(log.getAction())
            && "RiskAnalysis".equals(log.getEntityType())
            && log.getEntityId().equals(102L)
            && log.getCreatedBy().equals(997L)
        ));
    }

    // ── B-29: auditoría y persistencia de chunks inconsistentes ─────────────

    @Test
    void executeAnalysisAsync_b29_auditaYMarcaChunksInconsistentes() throws Exception {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(5L);
        analysis.setOrgId(10L);
        analysis.setCreatedBy(99L);
        analysis.setStatus("EN_PROGRESO");
        analysis.setInputDocuments("[\"doc\"]");

        KnowledgeChunk inconsistent = new KnowledgeChunk();
        inconsistent.setChunkId("123");
        inconsistent.setContent("Contenido inconsistente");
        java.util.Map<String, Object> meta = new java.util.HashMap<>();
        meta.put("status", "INCONSISTENT");
        inconsistent.setMetadata(meta);

        when(repository.findById(5L)).thenReturn(Optional.of(analysis));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(chunkingService.chunkText(anyString(), anyInt(), anyInt())).thenReturn(List.of("chunk"));
        when(embeddingService.embed(anyString())).thenReturn(new float[1536]);
        when(supabaseService.searchSimilar(any(), any(), any(), any(), any(), anyInt()))
            .thenReturn(List.of(inconsistent));
        when(n8nOrchestrationService.callWithTimeout(any(N8NPayload.class), any(Duration.class)))
            .thenReturn("{\"globalScore\":100}");
        when(n8nOrchestrationService.getDefaultTimeout()).thenReturn(Duration.ofMinutes(5));

        RiskAnalysis result = service.executeAnalysisAsync(5L, Map.of()).get();

        verify(chunkingService).chunkText(eq("doc"), eq(500), eq(50));
        verify(supabaseService).searchSimilar(any(float[].class), eq("00000000-0000-0000-0000-000000000010"), isNull(), isNull(), isNull(), eq(10));
        verify(supabaseService).markChunksInconsistent(List.of("123"), "00000000-0000-0000-0000-000000000010");
        verify(riskAuditLogService).save(argThat(log ->
            log.getOrgId().equals(10L)
            && "INCONSISTENT_CHUNK".equals(log.getAction())
            && "KnowledgeChunk".equals(log.getEntityType())
            && log.getEntityId().equals(123L)
            && log.getCreatedBy().equals(99L)
        ));
        assertEquals("GENERADO", result.getStatus());
        verify(riskAnalysisNotificationService).notifyAnalysisCompleted(any(RiskAnalysis.class));
    }

    // ── B-31: editRisk + discardRisk + approveCase + rejectCase ─────────────

    @Test
    void editRisk_actualizaCamposYAudita() {
        RiskItem risk = new RiskItem();
        risk.setId(10L);
        risk.setAnalysisId(1L);
        risk.setName("Riesgo original");
        risk.setDescription("desc original");
        risk.setImpact("impacto original");
        risk.setCategories("[]");
        risk.setLevel("MEDIO");
        risk.setSortOrder(1);
        risk.setStatus("PENDIENTE");

        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(1L);
        analysis.setOrgId(100L);
        analysis.setCreatedBy(99L);

        EditRiskDTO dto = new EditRiskDTO();
        dto.setName("Riesgo editado");
        dto.setDescription("nueva descripción");
        dto.setImpact("nuevo impacto");
        dto.setLevel("ALTO");
        dto.setUpdatedBy(55L);

        when(riskItemRepository.findById(10L)).thenReturn(Optional.of(risk));
        when(riskItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findById(1L)).thenReturn(Optional.of(analysis));

        RiskItem result = service.editRisk(10L, dto);

        assertEquals("Riesgo editado", result.getName());
        assertEquals("nueva descripción", result.getDescription());
        assertEquals("ALTO", result.getLevel());
        assertEquals(55L, result.getUpdatedBy());
        assertNotNull(result.getUpdatedAt());

        verify(riskAuditLogService).save(argThat(log ->
            "EDITED".equals(log.getAction()) &&
            "RiskItem".equals(log.getEntityType()) &&
            log.getEntityId().equals(10L) &&
            log.getCreatedBy().equals(55L)
        ));
    }

    @Test
    void editRisk_notFound_lanzaIllegalArgument() {
        when(riskItemRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.editRisk(999L, new EditRiskDTO()));
    }

    @Test
    void discardRisk_marcaRechazadoYAudita() {
        RiskItem risk = new RiskItem();
        risk.setId(20L);
        risk.setAnalysisId(2L);
        risk.setStatus("PENDIENTE");

        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(2L);
        analysis.setOrgId(200L);
        analysis.setCreatedBy(88L);

        when(riskItemRepository.findById(20L)).thenReturn(Optional.of(risk));
        when(riskItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findById(2L)).thenReturn(Optional.of(analysis));

        RiskItem result = service.discardRisk(20L);

        assertEquals("RECHAZADO", result.getStatus());
        assertNotNull(result.getUpdatedAt());
        verify(riskAuditLogService).save(argThat(log ->
            "DISCARDED".equals(log.getAction()) &&
            "RiskItem".equals(log.getEntityType()) &&
            log.getEntityId().equals(20L)
        ));
    }

    @Test
    void discardRisk_notFound_lanzaIllegalArgument() {
        when(riskItemRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.discardRisk(999L));
    }

    @Test
    void approveCase_gov07_mismoUsuario_lanzaIllegalState() {
        SuggestedCase sc = new SuggestedCase();
        sc.setId(30L);
        sc.setAnalysisId(3L);
        sc.setStatus("PENDIENTE");

        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(3L);
        analysis.setOrgId(300L);
        analysis.setCreatedBy(77L);

        when(suggestedCaseRepository.findById(30L)).thenReturn(Optional.of(sc));
        when(repository.findById(3L)).thenReturn(Optional.of(analysis));

        assertThrows(IllegalStateException.class,
            () -> service.approveCase(30L, 77L),
            "GOV-07: el aprobador no puede ser el creador del análisis");

        verify(suggestedCaseRepository, never()).save(any());
    }

    @Test
    void approveCase_aprobadorDistinto_actualizaEstadoYAudita() {
        SuggestedCase sc = new SuggestedCase();
        sc.setId(31L);
        sc.setAnalysisId(3L);
        sc.setStatus("PENDIENTE");

        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(3L);
        analysis.setOrgId(300L);
        analysis.setCreatedBy(77L);

        TestCase mockTc = mock(TestCase.class);
        when(mockTc.getRandomId()).thenReturn("b33-test-uuid");

        when(suggestedCaseRepository.findById(31L)).thenReturn(Optional.of(sc));
        when(suggestedCaseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findById(3L)).thenReturn(Optional.of(analysis));
        when(riskTestCaseService.createFromSuggestedCase(any(), any())).thenReturn(mockTc);

        SuggestedCase result = service.approveCase(31L, 88L);

        assertEquals("APROBADO", result.getStatus());
        assertEquals(88L, result.getApprovedBy());
        assertNotNull(result.getApprovedAt());
        assertEquals("b33-test-uuid", result.getIncorporatedTcRandomId());
        verify(riskTestCaseService).createFromSuggestedCase(any(SuggestedCase.class), any(RiskAnalysis.class));
        verify(riskAuditLogService).save(argThat(log ->
            "APPROVED".equals(log.getAction()) &&
            "SuggestedCase".equals(log.getEntityType()) &&
            log.getEntityId().equals(31L) &&
            log.getCreatedBy().equals(88L)
        ));
        verify(riskAuditLogService).save(argThat(log ->
            "TEST_CASE_CREATED".equals(log.getAction()) &&
            "SuggestedCase".equals(log.getEntityType()) &&
            log.getEntityId().equals(31L)
        ));
    }

    @Test
    void approveCase_createFromSuggestedCaseFalla_noAuditaTestCaseCreated() {
        SuggestedCase sc = new SuggestedCase();
        sc.setId(32L);
        sc.setAnalysisId(3L);
        sc.setStatus("PENDIENTE");

        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(3L);
        analysis.setOrgId(300L);
        analysis.setCreatedBy(77L);

        when(suggestedCaseRepository.findById(32L)).thenReturn(Optional.of(sc));
        when(suggestedCaseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findById(3L)).thenReturn(Optional.of(analysis));
        when(riskTestCaseService.createFromSuggestedCase(any(), any()))
            .thenThrow(new IllegalArgumentException("Usuario no encontrado como UUID"));

        SuggestedCase result = service.approveCase(32L, 88L);

        assertEquals("APROBADO", result.getStatus());
        assertNull(result.getIncorporatedTcRandomId());
        verify(riskAuditLogService).save(argThat(log -> "APPROVED".equals(log.getAction())));
        verify(riskAuditLogService, never()).save(argThat(log -> "TEST_CASE_CREATED".equals(log.getAction())));
    }

    @Test
    void approveCase_notFound_lanzaIllegalArgument() {
        when(suggestedCaseRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.approveCase(999L, 1L));
    }

    @Test
    void rejectCase_marcaRechazadoYAudita() {
        SuggestedCase sc = new SuggestedCase();
        sc.setId(40L);
        sc.setAnalysisId(4L);
        sc.setStatus("PENDIENTE");

        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(4L);
        analysis.setOrgId(400L);
        analysis.setCreatedBy(66L);

        when(suggestedCaseRepository.findById(40L)).thenReturn(Optional.of(sc));
        when(suggestedCaseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findById(4L)).thenReturn(Optional.of(analysis));

        SuggestedCase result = service.rejectCase(40L);

        assertEquals("RECHAZADO", result.getStatus());
        verify(riskAuditLogService).save(argThat(log ->
            "REJECTED".equals(log.getAction()) &&
            "SuggestedCase".equals(log.getEntityType()) &&
            log.getEntityId().equals(40L)
        ));
    }

    @Test
    void rejectCase_notFound_lanzaIllegalArgument() {
        when(suggestedCaseRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.rejectCase(999L));
    }

    // ── B-31: retry + recalculate ────────────────────────────────────────────

    @Test
    void retry_fallido_creaNewAnalysisYLanzaAsync() {
        RiskAnalysis original = new RiskAnalysis();
        original.setId(200L);
        original.setOrgId(10L);
        original.setClientId(20L);
        original.setProductId(30L);
        original.setModuleId(40L);
        original.setContext("ctx");
        original.setCreatedBy(99L);
        original.setStatus("FALLIDO");
        original.setInputDocuments("[\"doc fallido\"]");

        RiskAnalysis savedNew = new RiskAnalysis();
        savedNew.setId(201L);
        savedNew.setStatus("EN_PROGRESO");
        savedNew.setInputDocuments("[\"doc fallido\"]");

        when(repository.findById(200L)).thenReturn(Optional.of(original));
        when(repository.save(argThat(a -> "EN_PROGRESO".equals(a.getStatus())))).thenReturn(savedNew);

        RiskAnalysis result = service.retry(200L);

        assertEquals("EN_PROGRESO", result.getStatus());
        assertEquals(201L, result.getId());
        verify(repository).save(argThat(a ->
            "EN_PROGRESO".equals(a.getStatus()) &&
            "[\"doc fallido\"]".equals(a.getInputDocuments()) &&
            a.getId() == null
        ));
        verify(riskAnalysisExecutor).execute(any(Runnable.class));
    }

    @Test
    void retry_noFallido_lanzaIllegalStateException() {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(210L);
        analysis.setStatus("GENERADO");

        when(repository.findById(210L)).thenReturn(Optional.of(analysis));

        assertThrows(IllegalStateException.class, () -> service.retry(210L));
        verify(repository, never()).save(any());
    }

    @Test
    void retry_notFound_lanzaIllegalArgument() {
        when(repository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.retry(999L));
    }

    @Test
    void retry_poolFull_eliminaHuerfanoYlanzaServiceBusy() {
        RiskAnalysis original = new RiskAnalysis();
        original.setId(220L);
        original.setOrgId(10L);
        original.setStatus("FALLIDO");
        original.setContext("ctx");
        original.setCreatedBy(1L);
        original.setInputDocuments("[\"doc\"]");

        RiskAnalysis savedNew = new RiskAnalysis();
        savedNew.setId(221L);

        when(repository.findById(220L)).thenReturn(Optional.of(original));
        when(repository.save(any())).thenReturn(savedNew);
        doThrow(new java.util.concurrent.RejectedExecutionException("Full"))
            .when(riskAnalysisExecutor).execute(any(Runnable.class));

        assertThrows(ServiceBusyException.class, () -> service.retry(220L));
        verify(repository).deleteById(221L);
    }

    @Test
    void recalculate_cualquierEstado_marcaRecalculadoYCreaNewAnalysis() {
        RiskAnalysis original = new RiskAnalysis();
        original.setId(300L);
        original.setOrgId(10L);
        original.setClientId(20L);
        original.setContext("ctx-recalc");
        original.setCreatedBy(99L);
        original.setStatus("GENERADO");
        original.setInputDocuments("[\"doc recalc\"]");

        RiskAnalysis savedNew = new RiskAnalysis();
        savedNew.setId(301L);
        savedNew.setStatus("EN_PROGRESO");

        when(repository.findById(300L)).thenReturn(Optional.of(original));
        when(repository.save(any())).thenAnswer(inv -> {
            RiskAnalysis a = inv.getArgument(0);
            return (a != null && a.getId() == null) ? savedNew : a;
        });

        RiskAnalysis result = service.recalculate(300L);

        assertEquals(301L, result.getId());
        verify(repository).save(argThat(a -> "RECALCULADO".equals(a.getStatus()) && a.getId() != null));
        verify(repository).save(argThat(a -> "EN_PROGRESO".equals(a.getStatus()) && a.getId() == null));
        verify(riskAnalysisExecutor).execute(any(Runnable.class));
    }

    @Test
    void recalculate_notFound_lanzaIllegalArgument() {
        when(repository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.recalculate(999L));
    }

    // ── CRUD básico ──────────────────────────────────────────────────────────

    @Test
    void findAll_returnsList() {
        when(repository.findAll()).thenReturn(Collections.emptyList());
        assertTrue(service.findAll().isEmpty());
    }

    @Test
    void findById_returnsOptional() {
        RiskAnalysis entity = new RiskAnalysis();
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        assertTrue(service.findById(1L).isPresent());
    }

    @Test
    void save_persistsEntity() {
        RiskAnalysis entity = new RiskAnalysis();
        when(repository.save(entity)).thenReturn(entity);
        assertEquals(entity, service.save(entity));
    }

    @Test
    void deleteById_deletesEntity() {
        doNothing().when(repository).deleteById(1L);
        service.deleteById(1L);
        verify(repository, times(1)).deleteById(1L);
    }

    // ── B-27: submitAnalysis ─────────────────────────────────────────────────

    @Test
    void submitAnalysis_p02_executorFull_noDejaHuerfano() {
        FileInput file = new FileInput("test.txt", "contenido de prueba".getBytes());

        FileParsingService.ParsedDocument parsed =
            new FileParsingService.ParsedDocument("test.txt", "txt", "OK", "contenido parseado");
        when(fileParsingService.parseByExtension(any(), eq("test.txt"))).thenReturn(parsed);

        AnonymizationService.AnonymizationResult anonResult =
            new AnonymizationService.AnonymizationResult("contenido anonimizado", Map.of());
        when(anonymizationService.anonymize("contenido parseado")).thenReturn(anonResult);

        RiskAnalysis saved = new RiskAnalysis();
        saved.setId(42L);
        when(repository.save(any())).thenReturn(saved);

        doThrow(new RejectedExecutionException("Pool full"))
            .when(riskAnalysisExecutor).execute(any(Runnable.class));

        assertThrows(ServiceBusyException.class, () ->
            service.submitAnalysis(10L, null, null, null, "ctx", 1L, List.of(file)));

        verify(repository).deleteById(42L);
    }

    @Test
    void submitAnalysis_ca05_sinArchivos_lanzaIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () ->
            service.submitAnalysis(10L, null, null, null, "ctx", 1L, List.of()));
    }

    // ── B-28: executeAnalysisAsync — pasos 1-8 ───────────────────────────────

    @Test
    void executeAnalysisAsync_hp02_conKBChunks_estadoGenerado() throws Exception {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(1L);
        analysis.setOrgId(10L);
        analysis.setStatus("EN_PROGRESO");
        analysis.setInputDocuments("[\"El sistema debe validar credenciales\"]");

        KnowledgeChunk chunk = new KnowledgeChunk("ch-001", "Regla de autenticación segura", null, Map.of());

        when(repository.findById(1L)).thenReturn(Optional.of(analysis));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(chunkingService.chunkText(anyString(), anyInt(), anyInt())).thenReturn(List.of("chunk-text"));
        when(embeddingService.embed(anyString())).thenReturn(new float[1536]);
        when(supabaseService.searchSimilar(any(), any(), any(), any(), any(), anyInt()))
            .thenReturn(List.of(chunk));
        String validResponse = "{\"globalScore\":80,\"risks\":[{\"title\":\"Auth risk\"}]}";
        when(n8nOrchestrationService.callWithTimeout(any(N8NPayload.class), any(Duration.class)))
            .thenReturn(validResponse);
        when(n8nOrchestrationService.getDefaultTimeout()).thenReturn(Duration.ofMinutes(5));

        RiskAnalysis result = service.executeAnalysisAsync(1L, Map.of()).get();

        assertEquals("GENERADO", result.getStatus());
        assertEquals(validResponse, result.getResult());
        verify(chunkingService).chunkText(eq("El sistema debe validar credenciales"), eq(500), eq(50));
        verify(supabaseService).searchSimilar(any(float[].class), eq("00000000-0000-0000-0000-000000000010"), isNull(), isNull(), isNull(), eq(10));
        verify(n8nOrchestrationService).callWithTimeout(
            argThat(p -> p.getKnowledgeChunks() != null &&
                         p.getKnowledgeChunks().contains("Regla de autenticación segura") &&
                         p.getExistingCaseTitles() != null),
            any(Duration.class));
    }

    @Test
    void executeAnalysisAsync_alt01_sinKB_continuaSinFallar() throws Exception {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(2L);
        analysis.setOrgId(10L);
        analysis.setStatus("EN_PROGRESO");
        analysis.setInputDocuments("[\"Documento sin base de conocimiento\"]");

        when(repository.findById(2L)).thenReturn(Optional.of(analysis));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(chunkingService.chunkText(anyString(), anyInt(), anyInt())).thenReturn(List.of("chunk"));
        when(embeddingService.embed(anyString())).thenReturn(new float[1536]);
        when(supabaseService.searchSimilar(any(), any(), any(), any(), any(), anyInt()))
            .thenReturn(List.of());
        String validResponse = "{\"globalScore\":60,\"risks\":[]}";
        when(n8nOrchestrationService.callWithTimeout(any(N8NPayload.class), any(Duration.class)))
            .thenReturn(validResponse);
        when(n8nOrchestrationService.getDefaultTimeout()).thenReturn(Duration.ofMinutes(5));

        RiskAnalysis result = service.executeAnalysisAsync(2L, Map.of()).get();

        assertEquals("GENERADO", result.getStatus());
        verify(chunkingService).chunkText(eq("Documento sin base de conocimiento"), eq(500), eq(50));
        verify(supabaseService).searchSimilar(any(float[].class), eq("00000000-0000-0000-0000-000000000010"), isNull(), isNull(), isNull(), eq(10));
        verify(n8nOrchestrationService).callWithTimeout(
            argThat(p -> p.getKnowledgeChunks() != null && p.getKnowledgeChunks().isEmpty()),
            any(Duration.class));
    }

    @Test
    void executeAnalysisAsync_notFound_retornaNull() throws Exception {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertNull(service.executeAnalysisAsync(99L, Map.of()).get());
    }

    @Test
    void executeAnalysisAsync_errorEnPipeline_estadoFallido() throws Exception {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(3L);
        analysis.setOrgId(10L);
        analysis.setStatus("EN_PROGRESO");
        analysis.setInputDocuments("[\"doc\"]");

        when(repository.findById(3L)).thenReturn(Optional.of(analysis));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(chunkingService.chunkText(anyString(), anyInt(), anyInt()))
            .thenThrow(new RuntimeException("Chunking error"));

        RiskAnalysis result = service.executeAnalysisAsync(3L, Map.of()).get();

        assertEquals("FALLIDO", result.getStatus());
        assertTrue(result.getErrorMessage().contains("Chunking error"));
    }
}
