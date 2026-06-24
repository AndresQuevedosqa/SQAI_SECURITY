package com.sqai.strategies.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.models.TestCase;
import com.sqai.strategies.dto.EditRiskDTO;
import com.sqai.strategies.dto.FileInput;
import com.sqai.strategies.dto.N8NPayload;
import com.sqai.strategies.dto.N8NResponse;
import com.sqai.strategies.entity.KnowledgeRule;
import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.entity.SuggestedCase;
import com.sqai.strategies.repository.KnowledgeRuleRepository;
import com.sqai.strategies.repository.RiskItemRepository;
import com.sqai.strategies.repository.SuggestedCaseRepository;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.model.KnowledgeChunk;
import com.sqai.strategies.exception.RiskDomainException;
import com.sqai.strategies.exception.ServiceBusyException;
import org.springframework.http.HttpStatus;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
public class RiskAnalysisService {
    private static final Logger logger = LoggerFactory.getLogger(RiskAnalysisService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final RiskAnalysisRepository repository;
    private final N8NOrchestrationService n8nOrchestrationService;
    private final FileParsingService fileParsingService;
    private final AnonymizationService anonymizationService;
    private final ThreadPoolTaskExecutor riskAnalysisExecutor;
    private final ChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final SupabaseClient supabaseService;
    private final RiskAuditLogService riskAuditLogService;
    private final RiskItemRepository riskItemRepository;
    private final SuggestedCaseRepository suggestedCaseRepository;
    private final KnowledgeRuleRepository knowledgeRuleRepository;
    private final DeduplicationService deduplicationService;
    private final RiskAnalysisNotificationService riskAnalysisNotificationService;
    private final RiskTestCaseService riskTestCaseService;

    @Autowired
    public RiskAnalysisService(RiskAnalysisRepository repository,
                               N8NOrchestrationService n8nOrchestrationService,
                               FileParsingService fileParsingService,
                               AnonymizationService anonymizationService,
                               @Qualifier("riskAnalysisExecutor") ThreadPoolTaskExecutor riskAnalysisExecutor,
                               ChunkingService chunkingService,
                               EmbeddingService embeddingService,
                               SupabaseClient supabaseService,
                               RiskAuditLogService riskAuditLogService,
                               RiskItemRepository riskItemRepository,
                               SuggestedCaseRepository suggestedCaseRepository,
                               KnowledgeRuleRepository knowledgeRuleRepository,
                               DeduplicationService deduplicationService,
                               RiskAnalysisNotificationService riskAnalysisNotificationService,
                               RiskTestCaseService riskTestCaseService) {
        this.repository = repository;
        this.n8nOrchestrationService = n8nOrchestrationService;
        this.fileParsingService = fileParsingService;
        this.anonymizationService = anonymizationService;
        this.riskAnalysisExecutor = riskAnalysisExecutor;
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
        this.supabaseService = supabaseService;
        this.riskAuditLogService = riskAuditLogService;
        this.riskItemRepository = riskItemRepository;
        this.suggestedCaseRepository = suggestedCaseRepository;
        this.knowledgeRuleRepository = knowledgeRuleRepository;
        this.deduplicationService = deduplicationService;
        this.riskAnalysisNotificationService = riskAnalysisNotificationService;
        this.riskTestCaseService = riskTestCaseService;
    }

    /**
     * B-27: Pipeline síncrono — parse → anonymize → persist(EN_PROGRESO) → submit al pool acotado.
     * P-02: Si el pool está lleno, elimina el registro huérfano y lanza ServiceBusyException.
     */
    @Transactional
    public RiskAnalysis submitAnalysis(Long orgId, Long clientId, Long productId, Long moduleId,
                                       String context, Long createdBy, List<FileInput> files) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("CA-05: Se requiere al menos un archivo de entrada");
        }

        List<String> anonymizedDocs = new ArrayList<>();
        for (FileInput file : files) {
            FileParsingService.ParsedDocument parsed = fileParsingService.parseByExtension(
                new ByteArrayInputStream(file.getContent()), file.getFileName());
            AnonymizationService.AnonymizationResult anonResult =
                anonymizationService.anonymize(parsed.normalizedContent);
            anonymizedDocs.add(anonResult.anonymizedText());
        }

        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setOrgId(orgId);
        analysis.setClientId(clientId);
        analysis.setProductId(productId);
        analysis.setModuleId(moduleId);
        analysis.setContext(context);
        analysis.setCreatedBy(createdBy);
        analysis.setCreatedAt(LocalDateTime.now());
        analysis.setGlobalScore(0);
        analysis.setStatus("EN_PROGRESO");
        try {
            analysis.setInputDocuments(MAPPER.writeValueAsString(anonymizedDocs));
        } catch (Exception e) {
            analysis.setInputDocuments("[]");
        }
        RiskAnalysis saved = repository.save(analysis);
        final Long savedId = saved.getId();

        // Submit AFTER commit so the async thread always finds the persisted row
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    riskAnalysisExecutor.execute(() -> executeAnalysisAsync(savedId, Map.of()));
                } catch (RejectedExecutionException e) {
                    repository.findById(savedId).ifPresent(orphan -> {
                        orphan.setStatus("FALLIDO");
                        orphan.setErrorMessage("ANALYSIS_QUEUE_FULL");
                        repository.save(orphan);
                    });
                }
            }
        });

        return saved;
    }

    /**
     * B-28: Pipeline asíncrono — pasos 1-8 del §5.2.
     * ALT-01: si Supabase retorna lista vacía (sin KB), el análisis continúa sin fallar.
     */
    @Async("riskAnalysisExecutor")
    public CompletableFuture<RiskAnalysis> executeAnalysisAsync(Long analysisId,
                                                                 Map<String, Object> payload) {
        RiskAnalysis analysis = repository.findById(analysisId).orElse(null);
        if (analysis == null) {
            logger.error("RiskAnalysis {} no encontrado", analysisId);
            return CompletableFuture.completedFuture(null);
        }
        analysis.setStatus("EN_PROGRESO");
        repository.save(analysis);

        try {
            // Paso 1: leer documentos anonimizados ya almacenados
            List<String> docs = parseInputDocuments(analysis.getInputDocuments());

            // Paso 2: chunking del texto combinado
            String combinedText = String.join(" ", docs);
            List<String> inputChunks = chunkingService.chunkText(combinedText, 500, 50);

            // Paso 3: embedding de los chunks unidos
            float[] queryEmbedding = embeddingService.embed(String.join(" ", inputChunks));

            // Paso 4: retrieval jerárquico desde Supabase (ALT-01: vacío si no hay KB)
            // Supabase exige org_id en formato UUID; convertimos el Long a UUID determinístico
            String orgStr     = analysis.getOrgId()     != null ? toSupabaseOrgId(analysis.getOrgId()) : null;
            String clientStr  = analysis.getClientId()  != null ? analysis.getClientId().toString()    : null;
            String productStr = analysis.getProductId() != null ? analysis.getProductId().toString()   : null;
            String moduleStr  = analysis.getModuleId()  != null ? analysis.getModuleId().toString()    : null;
            List<KnowledgeChunk> semanticChunks = supabaseService.searchSimilar(
                queryEmbedding, orgStr, clientStr, productStr, moduleStr, 15);

            // Paso 4b: cargar reglas de negocio activas desde MySQL para evaluación explícita por N8N.
            // Jerarquía inclusiva: aplican reglas de org, client, product y module del análisis.
            List<KnowledgeRule> activeRules = knowledgeRuleRepository.findActiveByOrgAndContext(
                analysis.getOrgId(), analysis.getClientId(), analysis.getProductId(), analysis.getModuleId());
            List<N8NPayload.BusinessRuleItem> businessRuleItems = activeRules.stream()
                .map(r -> new N8NPayload.BusinessRuleItem(r.getId(), r.getTitle(), r.getRule()))
                .collect(Collectors.toList());

            // Las KNOWLEDGE_RULE del org se incluyen SIEMPRE, sin importar similitud semántica.
            // Fallback: chunk_id con prefijo "rule-chunk-" se trata como KNOWLEDGE_RULE si source_type no está en metadata.
            List<KnowledgeChunk> ruleChunks = orgStr != null
                ? supabaseService.listChunksByOrg(orgStr, 100).stream()
                    .filter(c -> {
                        Map<String, Object> m = c.getMetadata() != null ? c.getMetadata() : Collections.emptyMap();
                        String st = m.containsKey("source_type") ? m.get("source_type").toString() : "";
                        return "KNOWLEDGE_RULE".equals(st)
                            || (st.isEmpty() && c.getChunkId() != null && c.getChunkId().startsWith("rule-chunk-"));
                    })
                    .collect(Collectors.toList())
                : Collections.emptyList();

            // Merge: reglas de negocio primero, luego chunks semánticos (deduplica por chunkId)
            Set<String> seenChunkIds = new HashSet<>();
            List<KnowledgeChunk> kbChunks = new ArrayList<>();
            for (KnowledgeChunk c : ruleChunks) {
                if (c.getChunkId() != null) seenChunkIds.add(c.getChunkId());
                kbChunks.add(c);
            }
            for (KnowledgeChunk c : semanticChunks) {
                if (c.getChunkId() == null || seenChunkIds.add(c.getChunkId())) {
                    kbChunks.add(c);
                }
            }

            // Paso 5: detectar chunks inconsistentes (GAP-03 — se persiste en B-29)
            // NOTA: No existe getStatus en KnowledgeChunk, se asume flag en metadata: status=INCONSISTENT
            List<KnowledgeChunk> inconsistentChunks = kbChunks.stream()
                .filter(c -> {
                    Object status = c.getMetadata() != null ? c.getMetadata().get("status") : null;
                    return "INCONSISTENT".equals(status);
                })
                .collect(Collectors.toList());
            boolean hasInconsistency = !inconsistentChunks.isEmpty();

            // Paso 9: marcar chunks inconsistentes en Supabase
            if (hasInconsistency) {
                List<String> chunkIds = inconsistentChunks.stream()
                        .map(KnowledgeChunk::getChunkId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList());
                supabaseService.markChunksInconsistent(chunkIds, orgStr);

                // Paso 10: auditar cada chunk inconsistente
                for (KnowledgeChunk chunk : inconsistentChunks) {
                    RiskAuditLog log = new RiskAuditLog();
                    log.setOrgId(analysis.getOrgId());
                    log.setAction("INCONSISTENT_CHUNK");
                    log.setEntityType("KnowledgeChunk");
                    log.setEntityId(chunk.getChunkId() != null ? Long.parseLong(chunk.getChunkId().replaceAll("\\D", "")) : null);
                    log.setCreatedAt(java.time.LocalDateTime.now());
                    log.setCreatedBy(analysis.getCreatedBy());
                    riskAuditLogService.save(log);
                }
            }

            // Paso 6: construir N8NPayload con docs + chunks + existingCaseTitles (§5.6 contrato)
            List<N8NPayload.KnowledgeChunkItem> chunkItems = kbChunks.stream()
                .filter(c -> c.getContent() != null)
                .map(c -> {
                    Map<String, Object> meta = c.getMetadata() != null ? c.getMetadata() : Collections.emptyMap();
                    String sourceType;
                    if (meta.containsKey("source_type")) {
                        sourceType = meta.get("source_type").toString();
                    } else if (meta.containsKey("sourceType")) {
                        sourceType = meta.get("sourceType").toString();
                    } else if (c.getChunkId() != null && c.getChunkId().startsWith("rule-chunk-")) {
                        sourceType = "KNOWLEDGE_RULE";
                    } else {
                        sourceType = "DOCUMENT";
                    }
                    Integer specificityLevel = meta.containsKey("specificity_level")
                        ? Integer.valueOf(meta.get("specificity_level").toString())
                        : meta.containsKey("specificityLevel")
                            ? Integer.valueOf(meta.get("specificityLevel").toString()) : 1;
                    String sourceSummary = meta.containsKey("source_summary")
                        ? meta.get("source_summary").toString()
                        : meta.containsKey("sourceSummary")
                            ? meta.get("sourceSummary").toString() : null;
                    String chunkStatus = meta.containsKey("status")
                        ? meta.get("status").toString() : "ACTIVE";
                    return new N8NPayload.KnowledgeChunkItem(
                        c.getChunkId(), sourceType, specificityLevel,
                        sourceSummary, c.getContent(), chunkStatus);
                })
                .collect(Collectors.toList());

            List<N8NPayload.DocumentItem> documentItems = new ArrayList<>();
            for (int i = 0; i < docs.size(); i++) {
                documentItems.add(new N8NPayload.DocumentItem(
                    "document-" + (i + 1) + ".txt", "txt", "NATURAL_LANGUAGE", docs.get(i)));
            }
            N8NPayload n8nPayload = new N8NPayload(
                analysisId, analysis.getOrgId(),
                analysis.getClientId(), analysis.getProductId(), analysis.getModuleId(),
                analysis.getContext(), documentItems
            );
            n8nPayload.setKnowledgeChunks(chunkItems);
            n8nPayload.setBusinessRules(businessRuleItems);
            n8nPayload.setExistingCaseTitles(List.of());
            n8nPayload.setHasKnowledgeInconsistency(hasInconsistency);

            // Paso 7: llamar N8N con timeout configurable
            String n8nResponseJson = n8nOrchestrationService.callWithTimeout(
                n8nPayload, n8nOrchestrationService.getDefaultTimeout());

            // Paso 8: parsear respuesta N8N
            N8NResponse n8nParsed = null;
            try {
                n8nParsed = MAPPER.readValue(n8nResponseJson, N8NResponse.class);
            } catch (Exception e) {
                logger.warn("[RiskAnalysis:{}] No se pudo parsear respuesta N8N: {}", analysisId, e.getMessage());
            }

            // Paso 9: actualizar globalScore + knowledgeAlert; marcar reglas inconsistentes en MySQL
            analysis.setKnowledgeAlert(hasInconsistency);
            if (n8nParsed != null) {
                if (n8nParsed.getGlobalScore() != null) analysis.setGlobalScore(n8nParsed.getGlobalScore());

                List<String> n8nInconsistentIds = n8nParsed.getInconsistentChunkIds();
                if (n8nInconsistentIds != null) {
                    for (String chunkId : n8nInconsistentIds) {
                        List<KnowledgeRule> rules = knowledgeRuleRepository.findByChunkIdsContaining(chunkId, analysis.getOrgId());
                        for (KnowledgeRule rule : rules) {
                            rule.setStatus("INCONSISTENT");
                            knowledgeRuleRepository.save(rule);
                        }
                    }
                }
            }

            // Paso 10: calcular cobertura por reglas (total activas vs reglas violadas/incumplidas)
            int coverageTotal = activeRules.size();
            long distinctViolated = n8nParsed != null && n8nParsed.getRisks() != null
                ? n8nParsed.getRisks().stream()
                    .map(N8NResponse.RiskDto::getViolatedRuleId)
                    .filter(Objects::nonNull)
                    .distinct().count()
                : 0L;
            int coverageCovered = (int) Math.max(0, coverageTotal - distinctViolated);
            analysis.setCoverageTotal(coverageTotal);
            analysis.setCoverageCovered(coverageCovered);

            // Pasos 11-12: persistir RiskItems y SuggestedCases desde la respuesta N8N
            Map<Integer, Long> sortOrderToRiskItemId = new HashMap<>();
            // Mapa sortOrder → knowledgeRuleId para propagar la regla violada al SuggestedCase
            Map<Integer, Long> sortOrderToKnowledgeRuleId = new HashMap<>();
            if (n8nParsed != null) {
                List<N8NResponse.RiskDto> risks = n8nParsed.getRisks();
                if (risks != null && !risks.isEmpty()) {
                    List<N8NResponse.RiskDto> dedupedRisks =
                        deduplicationService.deduplicateByTitle(risks, N8NResponse.RiskDto::getName, new ArrayList<>());
                    for (N8NResponse.RiskDto dto : dedupedRisks) {
                        RiskItem item = new RiskItem();
                        item.setAnalysisId(analysisId);
                        item.setName(dto.getName() != null ? dto.getName() : "Sin nombre");
                        item.setDescription(dto.getDescription() != null ? dto.getDescription() : "");
                        item.setImpact(dto.getImpact() != null ? dto.getImpact() : "");
                        item.setMissingScenario(dto.getMissingScenario());
                        List<String> cats = dto.getCategories();
                        item.setCategories(cats != null && !cats.isEmpty()
                            ? "[\"" + String.join("\",\"", cats) + "\"]" : "[]");
                        item.setLevel(dto.getLevel() != null ? dto.getLevel() : "MEDIO");
                        item.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
                        item.setStatus("ACTIVO");
                        if (dto.getViolatedRuleId() != null) {
                            item.setKnowledgeRuleId(dto.getViolatedRuleId());
                        }
                        RiskItem saved = riskItemRepository.save(item);
                        if (dto.getSortOrder() != null) {
                            sortOrderToRiskItemId.put(dto.getSortOrder(), saved.getId());
                            if (dto.getViolatedRuleId() != null) {
                                sortOrderToKnowledgeRuleId.put(dto.getSortOrder(), dto.getViolatedRuleId());
                            }
                        }
                    }
                }

                List<N8NResponse.SuggestedCaseDto> cases = n8nParsed.getSuggestedCases();
                if (cases != null && !cases.isEmpty()) {
                    List<N8NResponse.SuggestedCaseDto> dedupedCases =
                        deduplicationService.deduplicateByTitle(cases, N8NResponse.SuggestedCaseDto::getTitle, new ArrayList<>());
                    for (N8NResponse.SuggestedCaseDto dto : dedupedCases) {
                        SuggestedCase sc = new SuggestedCase();
                        sc.setAnalysisId(analysisId);
                        String title = dto.getTitle() != null ? dto.getTitle() : "Sin título";
                        String origin = dto.getOrigin() != null ? dto.getOrigin() : "AI";
                        boolean hasRncPrefix = dto.isHasRncPrefix();

                        // Si el riesgo relacionado proviene de una regla violada, heredar knowledgeRuleId
                        // y forzar origen KNOWLEDGE_BASE + prefijo RNC-
                        Long ruleIdForCase = dto.getRelatedRiskSortOrder() != null
                            ? sortOrderToKnowledgeRuleId.get(dto.getRelatedRiskSortOrder())
                            : null;
                        if (ruleIdForCase != null) {
                            sc.setKnowledgeRuleId(ruleIdForCase);
                            origin = "KNOWLEDGE_BASE";
                            hasRncPrefix = true;
                        }

                        if (hasRncPrefix && !title.startsWith("RNC-")) title = "RNC-" + title;
                        sc.setTitle(title);
                        sc.setDescription(dto.getDescription() != null ? dto.getDescription() : "");
                        sc.setOrigin(origin);
                        sc.setKnowledgeChunkId(dto.getKnowledgeChunkId());
                        sc.setHasRncPrefix(hasRncPrefix);
                        sc.setInconsistentSource(hasInconsistency);
                        sc.setStatus("PENDIENTE");
                        if (dto.getRelatedRiskSortOrder() != null
                                && sortOrderToRiskItemId.containsKey(dto.getRelatedRiskSortOrder())) {
                            sc.setRiskItemId(sortOrderToRiskItemId.get(dto.getRelatedRiskSortOrder()));
                        }
                        suggestedCaseRepository.save(sc);
                    }
                }
            }

            // Paso 13: persistir análisis como GENERADO + auditar
            analysis.setStatus("GENERADO");
            analysis.setResult(n8nResponseJson);
            repository.save(analysis);

            RiskAuditLog genLog = new RiskAuditLog();
            genLog.setOrgId(analysis.getOrgId());
            genLog.setAction("GENERATED");
            genLog.setEntityType("RiskAnalysis");
            genLog.setEntityId(analysisId);
            genLog.setCreatedAt(LocalDateTime.now());
            genLog.setCreatedBy(analysis.getCreatedBy());
            riskAuditLogService.save(genLog);

            // Notificación in-app RISK_ANALYSIS_COMPLETED (B-29 paso 13)
            riskAnalysisNotificationService.notifyAnalysisCompleted(analysis);

            logger.info("[RiskAnalysis:{}] GENERADO. kbChunks={} activeRules={} violated={} hasInconsistency={} risks={} cases={}",
                analysisId, kbChunks.size(), activeRules.size(), distinctViolated, hasInconsistency,
                n8nParsed != null && n8nParsed.getRisks() != null ? n8nParsed.getRisks().size() : 0,
                n8nParsed != null && n8nParsed.getSuggestedCases() != null ? n8nParsed.getSuggestedCases().size() : 0);
            return CompletableFuture.completedFuture(analysis);

        } catch (Exception ex) {
            logger.error("[RiskAnalysis:{}] Error: {}", analysisId, ex.getMessage(), ex);
            return markFailed(analysis, ex.getMessage());
        }
    }

    private CompletableFuture<RiskAnalysis> markFailed(RiskAnalysis analysis, String errorMsg) {
        analysis.setStatus("FALLIDO");
        analysis.setErrorMessage(errorMsg);
        repository.save(analysis);
        return CompletableFuture.completedFuture(analysis);
    }

    private static String toSupabaseOrgId(Long orgId) {
        return String.format("00000000-0000-0000-0000-%012d", orgId);
    }

    private List<String> parseInputDocuments(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return MAPPER.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of(json);
        }
    }

    public List<RiskItem> findRisksByAnalysisId(Long analysisId) {
        return riskItemRepository.findByAnalysisId(analysisId);
    }

    public List<SuggestedCase> findCasesByAnalysisId(Long analysisId) {
        return suggestedCaseRepository.findByAnalysisId(analysisId);
    }

    public List<RiskAnalysis> findAll() {
        return repository.findAll();
    }

    public Optional<RiskAnalysis> findById(Long id) {
        return repository.findById(id);
    }

    @Transactional
    public RiskAnalysis save(RiskAnalysis analysis) {
        return repository.save(analysis);
    }

    @Transactional
    public void deleteById(Long id) {
        repository.deleteById(id);
    }

    /**
     * B-31: ERR-02 — re-envía un análisis FALLIDO al pipeline asíncrono sin re-subir archivos (GAP-01).
     * Lanza IllegalStateException si el análisis no está en estado FALLIDO.
     */
    @Transactional
    public RiskAnalysis retry(Long failedAnalysisId) {
        RiskAnalysis original = repository.findById(failedAnalysisId)
                .orElseThrow(() -> new RiskDomainException("ANALYSIS_NOT_FOUND", HttpStatus.NOT_FOUND,
                    "Análisis no encontrado: " + failedAnalysisId));
        if (!"FALLIDO".equals(original.getStatus())) {
            throw new RiskDomainException("ANALYSIS_NOT_FAILED", HttpStatus.CONFLICT,
                "Solo se puede reintentar un análisis en estado FALLIDO. Estado actual: " + original.getStatus());
        }

        RiskAnalysis newAnalysis = copyAnalysis(original);
        RiskAnalysis saved = repository.save(newAnalysis);
        final Long savedId = saved.getId();

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    riskAnalysisExecutor.execute(() -> executeAnalysisAsync(savedId, Map.of()));
                } catch (RejectedExecutionException e) {
                    repository.findById(savedId).ifPresent(orphan -> {
                        orphan.setStatus("FALLIDO");
                        orphan.setErrorMessage("ANALYSIS_QUEUE_FULL");
                        repository.save(orphan);
                    });
                }
            }
        });

        return saved;
    }

    /**
     * B-31: ALT-04 — fuerza re-ejecución del pipeline para cualquier estado.
     * Marca el análisis anterior como RECALCULADO y crea uno nuevo.
     */
    @Transactional
    public RiskAnalysis recalculate(Long analysisId) {
        RiskAnalysis original = repository.findById(analysisId)
                .orElseThrow(() -> new RiskDomainException("ANALYSIS_NOT_FOUND", HttpStatus.NOT_FOUND,
                    "Análisis no encontrado: " + analysisId));

        original.setStatus("RECALCULADO");
        repository.save(original);

        RiskAnalysis newAnalysis = copyAnalysis(original);
        RiskAnalysis saved = repository.save(newAnalysis);
        final Long savedId = saved.getId();

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    riskAnalysisExecutor.execute(() -> executeAnalysisAsync(savedId, Map.of()));
                } catch (RejectedExecutionException e) {
                    repository.findById(savedId).ifPresent(orphan -> {
                        orphan.setStatus("FALLIDO");
                        orphan.setErrorMessage("ANALYSIS_QUEUE_FULL");
                        repository.save(orphan);
                    });
                }
            }
        });

        return saved;
    }

    private RiskAnalysis copyAnalysis(RiskAnalysis source) {
        RiskAnalysis copy = new RiskAnalysis();
        copy.setOrgId(source.getOrgId());
        copy.setClientId(source.getClientId());
        copy.setProductId(source.getProductId());
        copy.setModuleId(source.getModuleId());
        copy.setContext(source.getContext());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(LocalDateTime.now());
        copy.setGlobalScore(0);
        copy.setStatus("EN_PROGRESO");
        copy.setInputDocuments(source.getInputDocuments());
        return copy;
    }

    /**
     * B-31: CA-17 — edita campos de un RiskItem existente. Rol ANALISTA bloqueado en capa de controller (B-35).
     */
    @Transactional
    public RiskItem editRisk(Long riskId, EditRiskDTO dto) {
        RiskItem risk = riskItemRepository.findById(riskId)
                .orElseThrow(() -> new RiskDomainException("RISK_NOT_FOUND", HttpStatus.NOT_FOUND,
                    "Riesgo no encontrado: " + riskId));

        if (dto.getName() != null)            risk.setName(dto.getName());
        if (dto.getDescription() != null)     risk.setDescription(dto.getDescription());
        if (dto.getImpact() != null)          risk.setImpact(dto.getImpact());
        if (dto.getMissingScenario() != null) risk.setMissingScenario(dto.getMissingScenario());
        if (dto.getCategories() != null)      risk.setCategories(dto.getCategories());
        if (dto.getLevel() != null)           risk.setLevel(dto.getLevel());
        risk.setUpdatedBy(dto.getUpdatedBy());
        risk.setUpdatedAt(LocalDateTime.now());

        RiskItem saved = riskItemRepository.save(risk);

        RiskAnalysis analysis = repository.findById(risk.getAnalysisId()).orElse(null);
        RiskAuditLog log = new RiskAuditLog();
        log.setOrgId(analysis != null ? analysis.getOrgId() : null);
        log.setAction("EDITED");
        log.setEntityType("RiskItem");
        log.setEntityId(riskId);
        log.setCreatedAt(LocalDateTime.now());
        log.setCreatedBy(dto.getUpdatedBy());
        riskAuditLogService.save(log);

        return saved;
    }

    /**
     * B-31: descarta un riesgo marcándolo como RECHAZADO (soft-delete lógico).
     */
    @Transactional
    public RiskItem discardRisk(Long riskId) {
        RiskItem risk = riskItemRepository.findById(riskId)
                .orElseThrow(() -> new RiskDomainException("RISK_NOT_FOUND", HttpStatus.NOT_FOUND,
                    "Riesgo no encontrado: " + riskId));

        risk.setStatus("RECHAZADO");
        risk.setUpdatedAt(LocalDateTime.now());
        RiskItem saved = riskItemRepository.save(risk);

        RiskAnalysis analysis = repository.findById(risk.getAnalysisId()).orElse(null);
        RiskAuditLog log = new RiskAuditLog();
        log.setOrgId(analysis != null ? analysis.getOrgId() : null);
        log.setAction("DISCARDED");
        log.setEntityType("RiskItem");
        log.setEntityId(riskId);
        log.setCreatedAt(LocalDateTime.now());
        log.setCreatedBy(analysis != null ? analysis.getCreatedBy() : null);
        riskAuditLogService.save(log);

        return saved;
    }

    /**
     * B-31 + B-33: GOV-07 — aprueba un SuggestedCase validando aprobador ≠ creador del análisis.
     * Crea un TestCase vinculado (B-33) si el usuario y la LibraryApplication existen en BD.
     */
    @Transactional
    public SuggestedCase approveCase(Long caseId, Long approverId) {
        SuggestedCase suggestedCase = suggestedCaseRepository.findById(caseId)
                .orElseThrow(() -> new RiskDomainException("CASE_NOT_FOUND", HttpStatus.NOT_FOUND,
                    "Caso sugerido no encontrado: " + caseId));

        if (!"PENDIENTE".equals(suggestedCase.getStatus())) {
            throw new RiskDomainException("CASE_ALREADY_PROCESSED", HttpStatus.CONFLICT,
                "El caso ya fue procesado. Estado actual: " + suggestedCase.getStatus());
        }

        RiskAnalysis analysis = repository.findById(suggestedCase.getAnalysisId())
                .orElseThrow(() -> new RiskDomainException("ANALYSIS_NOT_FOUND", HttpStatus.NOT_FOUND,
                    "Análisis no encontrado: " + suggestedCase.getAnalysisId()));

        if (approverId.equals(analysis.getCreatedBy())) {
            throw new RiskDomainException("SELF_APPROVAL_NOT_ALLOWED", HttpStatus.FORBIDDEN,
                "GOV-07: El aprobador no puede ser el mismo usuario que creó el análisis");
        }

        suggestedCase.setStatus("APROBADO");
        suggestedCase.setApprovedBy(approverId);
        suggestedCase.setApprovedAt(LocalDateTime.now());

        // B-33: crear TestCase en test_cases vinculado a este SuggestedCase
        boolean testCaseCreated = false;
        try {
            TestCase tc = riskTestCaseService.createFromSuggestedCase(suggestedCase, analysis);
            suggestedCase.setIncorporatedTcRandomId(tc.getRandomId());
            testCaseCreated = true;
        } catch (Exception ex) {
            logger.warn("[approveCase:{}] No se pudo crear TestCase: {}", caseId, ex.getMessage());
        }

        SuggestedCase saved = suggestedCaseRepository.save(suggestedCase);

        RiskAuditLog log = new RiskAuditLog();
        log.setOrgId(analysis.getOrgId());
        log.setAction("APPROVED");
        log.setEntityType("SuggestedCase");
        log.setEntityId(caseId);
        log.setCreatedAt(LocalDateTime.now());
        log.setCreatedBy(approverId);
        riskAuditLogService.save(log);

        if (testCaseCreated) {
            RiskAuditLog tcLog = new RiskAuditLog();
            tcLog.setOrgId(analysis.getOrgId());
            tcLog.setAction("TEST_CASE_CREATED");
            tcLog.setEntityType("SuggestedCase");
            tcLog.setEntityId(caseId);
            tcLog.setCreatedAt(LocalDateTime.now());
            tcLog.setCreatedBy(approverId);
            riskAuditLogService.save(tcLog);
        }

        return saved;
    }

    /**
     * B-31: RN-09 — rechaza un SuggestedCase marcándolo como RECHAZADO.
     */
    @Transactional
    public SuggestedCase rejectCase(Long caseId) {
        SuggestedCase suggestedCase = suggestedCaseRepository.findById(caseId)
                .orElseThrow(() -> new RiskDomainException("CASE_NOT_FOUND", HttpStatus.NOT_FOUND,
                    "Caso sugerido no encontrado: " + caseId));

        if (!"PENDIENTE".equals(suggestedCase.getStatus())) {
            throw new RiskDomainException("CASE_ALREADY_PROCESSED", HttpStatus.CONFLICT,
                "El caso ya fue procesado. Estado actual: " + suggestedCase.getStatus());
        }

        suggestedCase.setStatus("RECHAZADO");
        SuggestedCase saved = suggestedCaseRepository.save(suggestedCase);

        RiskAnalysis analysis = repository.findById(suggestedCase.getAnalysisId()).orElse(null);
        RiskAuditLog log = new RiskAuditLog();
        log.setOrgId(analysis != null ? analysis.getOrgId() : null);
        log.setAction("REJECTED");
        log.setEntityType("SuggestedCase");
        log.setEntityId(caseId);
        log.setCreatedAt(LocalDateTime.now());
        log.setCreatedBy(analysis != null ? analysis.getCreatedBy() : null);
        riskAuditLogService.save(log);

        return saved;
    }

    @Transactional
    public RiskAnalysis accept(Long analysisId, boolean newKnowledgeWorthy) {
        RiskAnalysis analysis = repository.findById(analysisId)
                .orElseThrow(() -> new RiskDomainException("ANALYSIS_NOT_FOUND", HttpStatus.NOT_FOUND,
                    "Análisis no encontrado: " + analysisId));
        if (!"GENERADO".equals(analysis.getStatus())) {
            throw new RiskDomainException("ANALYSIS_NOT_IN_VALID_STATE", HttpStatus.CONFLICT,
                "Solo se puede aceptar un análisis en estado GENERADO. Estado actual: " + analysis.getStatus());
        }
        analysis.setStatus("ACEPTADO");
        repository.save(analysis);

        if (newKnowledgeWorthy) {
            List<String> docs = parseInputDocuments(analysis.getInputDocuments());
            // Supabase exige org_id en formato UUID; convertimos el Long a UUID determinístico
            String orgUuid = toSupabaseOrgId(analysis.getOrgId());
            List<KnowledgeChunk> chunks = new ArrayList<>();
            for (int i = 0; i < docs.size(); i++) {
                String content = docs.get(i);
                float[] embedding = embeddingService.embed(content);
                KnowledgeChunk chunk = new KnowledgeChunk();
                chunk.setChunkId("analysis-" + analysisId + "-chunk-" + i);
                chunk.setContent(content);
                chunk.setEmbedding(embedding);
                chunk.setOrgId(analysis.getOrgId());
                chunk.setClientId(analysis.getClientId());
                chunk.setProductId(analysis.getProductId());
                chunk.setModuleId(analysis.getModuleId());
                Map<String, Object> meta = new java.util.HashMap<>();
                meta.put("source_type", "PREVIOUS_ANALYSIS");
                meta.put("orgId", orgUuid);
                chunk.setMetadata(meta);
                chunks.add(chunk);
            }
            supabaseService.upsertChunks(chunks);
        }

        // Auditoría
        RiskAuditLog log = new RiskAuditLog();
        log.setOrgId(analysis.getOrgId());
        log.setAction("ACCEPTED");
        log.setEntityType("RiskAnalysis");
        log.setEntityId(analysis.getId());
        log.setCreatedAt(java.time.LocalDateTime.now());
        log.setCreatedBy(analysis.getCreatedBy());
        riskAuditLogService.save(log);

        return analysis;
    }

    @Transactional
    public RiskAnalysis reject(Long analysisId) {
        RiskAnalysis analysis = repository.findById(analysisId)
                .orElseThrow(() -> new RiskDomainException("ANALYSIS_NOT_FOUND", HttpStatus.NOT_FOUND,
                    "Análisis no encontrado: " + analysisId));
        if (!"GENERADO".equals(analysis.getStatus())) {
            throw new RiskDomainException("ANALYSIS_NOT_IN_VALID_STATE", HttpStatus.CONFLICT,
                "Solo se puede rechazar un análisis en estado GENERADO. Estado actual: " + analysis.getStatus());
        }
        analysis.setStatus("RECHAZADO");
        repository.save(analysis);

        // Auditoría
        RiskAuditLog log = new RiskAuditLog();
        log.setOrgId(analysis.getOrgId());
        log.setAction("REJECTED");
        log.setEntityType("RiskAnalysis");
        log.setEntityId(analysis.getId());
        log.setCreatedAt(java.time.LocalDateTime.now());
        log.setCreatedBy(analysis.getCreatedBy());
        riskAuditLogService.save(log);

        return analysis;
    }

    public Page<RiskAnalysis> listAnalyses(Long orgId, String status, Pageable pageable) {
        if (status != null && !status.isBlank()) {
            return repository.findByOrgIdAndStatus(orgId, status, pageable);
        }
        return repository.findByOrgId(orgId, pageable);
    }
}
