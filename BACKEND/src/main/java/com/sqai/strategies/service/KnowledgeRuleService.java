package com.sqai.strategies.service;

import com.sqai.strategies.dto.CreateKnowledgeRuleRequest;
import com.sqai.strategies.dto.DeleteRuleResponse;
import com.sqai.strategies.dto.KnowledgeChunkSummary;
import com.sqai.strategies.dto.KnowledgeRuleDTO;
import com.sqai.strategies.dto.KnowledgeRuleListResponse;
import com.sqai.strategies.entity.KnowledgeRule;
import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.entity.KnowledgeOrgMapping;
import com.sqai.strategies.repository.KnowledgeOrgMappingRepository;
import com.sqai.strategies.repository.KnowledgeRuleRepository;
import com.sqai.strategies.model.KnowledgeChunk;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class KnowledgeRuleService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeRuleService.class);

    private final KnowledgeRuleRepository repository;
    private final KnowledgeOrgMappingRepository orgMappingRepository;
    private final AnonymizationService anonymizationService;
    private final ChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final SupabaseClient supabaseClient;
    private final RiskAuditLogService auditLogService;

    public KnowledgeRuleService(KnowledgeRuleRepository repository,
                                KnowledgeOrgMappingRepository orgMappingRepository,
                                AnonymizationService anonymizationService,
                                ChunkingService chunkingService,
                                EmbeddingService embeddingService,
                                SupabaseClient supabaseClient,
                                RiskAuditLogService auditLogService) {
        this.repository = repository;
        this.orgMappingRepository = orgMappingRepository;
        this.anonymizationService = anonymizationService;
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
        this.supabaseClient = supabaseClient;
        this.auditLogService = auditLogService;
    }

    /**
     * B-24/B-34: anonymize → chunk → embed → persist(MySQL) → upsert(Supabase) → audit CREATED → DTO
     */
    @Transactional
    public KnowledgeRuleDTO createRule(CreateKnowledgeRuleRequest request) {
        AnonymizationService.AnonymizationResult anonResult =
                anonymizationService.anonymize(request.getContent());
        String anonymizedContent = anonResult.anonymizedText();

        List<String> chunks = chunkingService.chunkText(anonymizedContent, 500, 50);

        KnowledgeRule rule = new KnowledgeRule();
        rule.setOrgId(request.getOrgId());
        rule.setClientId(request.getClientId());
        rule.setProductId(request.getProductId());
        rule.setModuleId(request.getModuleId());
        rule.setTitle(request.getTitle());
        rule.setCreatedBy(request.getCreatedBy());
        rule.setCreatedAt(LocalDateTime.now());
        rule.setStatus("ACTIVE");
        rule.setContext(computeContext(request));

        List<String> newChunkIds = new ArrayList<>();
        List<KnowledgeChunk> knowledgeChunks = buildChunks(chunks, rule, newChunkIds);
        rule.setRule(anonymizedContent);
        rule.setChunkIds(String.join(",", newChunkIds));

        KnowledgeRule saved = repository.save(rule);

        if (!knowledgeChunks.isEmpty()) {
            supabaseClient.upsertChunks(knowledgeChunks);
        }

        audit(saved, "CREATED");
        return new KnowledgeRuleDTO(saved, anonResult.counts());
    }

    /**
     * B-25/B-34: anonymize nuevo contenido → markChunksObsolete → rechunk → embed → upsert → audit UPDATED.
     */
    @Transactional
    public KnowledgeRuleDTO editRule(Long id, String newContent, String newTitle) {
        KnowledgeRule rule = repository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("KnowledgeRule no encontrada: " + id));

        AnonymizationService.AnonymizationResult anonResult =
                anonymizationService.anonymize(newContent);
        String anonymizedContent = anonResult.anonymizedText();

        List<String> oldChunkIds = parseChunkIds(rule.getChunkIds());
        supabaseClient.markChunksObsolete(oldChunkIds, toSupabaseOrgId(rule.getOrgId()));

        List<String> chunks = chunkingService.chunkText(anonymizedContent, 500, 50);
        List<String> newChunkIds = new ArrayList<>();
        List<KnowledgeChunk> knowledgeChunks = buildChunks(chunks, rule, newChunkIds);

        if (newTitle != null) rule.setTitle(newTitle);
        rule.setRule(anonymizedContent);
        rule.setChunkIds(String.join(",", newChunkIds));
        rule.setUpdatedAt(LocalDateTime.now());

        KnowledgeRule saved = repository.save(rule);

        if (!knowledgeChunks.isEmpty()) {
            supabaseClient.upsertChunks(knowledgeChunks);
        }

        audit(saved, "UPDATED");
        return new KnowledgeRuleDTO(saved, anonResult.counts());
    }

    /**
     * B-25/B-34: eliminación lógica — status=OBSOLETE, markChunksObsolete en Supabase, audit DELETED.
     */
    @Transactional
    public DeleteRuleResponse deleteRule(Long id) {
        KnowledgeRule rule = repository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("KnowledgeRule no encontrada: " + id));

        List<String> chunkIds = parseChunkIds(rule.getChunkIds());
        supabaseClient.markChunksObsolete(chunkIds, toSupabaseOrgId(rule.getOrgId()));

        rule.setStatus("OBSOLETE");
        LocalDateTime deletedAt = LocalDateTime.now();
        rule.setUpdatedAt(deletedAt);
        repository.save(rule);

        audit(rule, "DELETED");
        return new DeleteRuleResponse(id, "OBSOLETE", deletedAt);
    }

    /**
     * B-26/B-34: lista paginada con filtros. Retorna KnowledgeRuleListResponse con breakdown.
     */
    public KnowledgeRuleListResponse listRules(Long orgId, Long clientId, Long productId,
                                               Long moduleId, String status, Pageable pageable) {
        Page<KnowledgeRule> page = repository.findByFilters(orgId, clientId, productId,
                                                            moduleId, status, pageable);
        List<KnowledgeRuleDTO> items = page.getContent().stream()
                .map(r -> new KnowledgeRuleDTO(r, null))
                .collect(Collectors.toList());

        List<KnowledgeRule> all = page.getContent();
        long activeCount = all.stream().filter(r -> "ACTIVE".equals(r.getStatus())).count();
        long inconsistentCount = all.stream().filter(r -> "INCONSISTENT".equals(r.getStatus())).count();
        Map<String, Long> breakdown = new HashMap<>();
        breakdown.put("ORGANIZATION", all.stream().filter(r -> r.getClientId() == null).count());
        breakdown.put("CLIENT", all.stream().filter(r -> r.getClientId() != null && r.getProductId() == null).count());
        breakdown.put("PRODUCT", all.stream().filter(r -> r.getProductId() != null && r.getModuleId() == null).count());
        breakdown.put("MODULE", all.stream().filter(r -> r.getModuleId() != null).count());

        return new KnowledgeRuleListResponse(items, page.getTotalElements(),
                pageable.getPageNumber(), pageable.getPageSize(),
                activeCount, inconsistentCount, breakdown);
    }

    /**
     * B-26/B-34: vista admin — chunks de Supabase con sourceSummary ≤ 500 chars. NG-05: sin embedding.
     */
    public List<KnowledgeChunkSummary> adminView(String orgId, int topK) {
        String supabaseOrgId;
        try {
            supabaseOrgId = toSupabaseOrgId(Long.parseLong(orgId));
        } catch (NumberFormatException e) {
            supabaseOrgId = orgId;
        }
        return supabaseClient.listChunksByOrg(supabaseOrgId, topK).stream()
            .map(chunk -> {
                String content = chunk.getContent();
                String summary = (content != null && content.length() > 500)
                    ? content.substring(0, 500)
                    : content;
                return new KnowledgeChunkSummary(chunk.getChunkId(), summary);
            })
            .collect(Collectors.toList());
    }

    /**
     * Resuelve el FEAT-10 Long orgId para un UUID de organización Kraken.
     * Si ya existe en knowledge_org_mapping lo devuelve; si no, crea una entrada nueva (auto-increment).
     * SQA está pre-sembrado como id=1 para preservar datos existentes.
     */
    @Transactional
    public Long resolveOrgId(String krakenOrgUuid) {
        return orgMappingRepository.findByKrakenOrgUuid(krakenOrgUuid)
            .map(KnowledgeOrgMapping::getId)
            .orElseGet(() -> {
                KnowledgeOrgMapping mapping = new KnowledgeOrgMapping();
                mapping.setKrakenOrgUuid(krakenOrgUuid);
                mapping.setCreatedAt(java.time.LocalDateTime.now());
                return orgMappingRepository.save(mapping).getId();
            });
    }

    /**
     * B-26 DA-02: valida que el createdBy tenga registros en el orgId solicitado.
     * Impide que usuarios no-SUPERADMIN consulten reglas de organizaciones ajenas.
     * Si el usuario aún no tiene reglas (lista vacía), se permite el acceso (bootstrapping).
     */
    public void enforceOrgAccess(Long orgId, Long createdBy) {
        List<Long> allowedOrgIds = repository.findOrgIdsByCreatedByIn(List.of(createdBy));
        if (!allowedOrgIds.isEmpty() && !allowedOrgIds.contains(orgId)) {
            throw new AccessDeniedException(
                "Acceso denegado: el orgId solicitado no está autorizado para el usuario con createdBy=" + createdBy);
        }
    }

    public List<KnowledgeRule> findAll() {
        return repository.findAll();
    }

    public Optional<KnowledgeRule> findById(Long id) {
        return repository.findById(id);
    }

    @Transactional
    public KnowledgeRule save(KnowledgeRule rule) {
        return repository.save(rule);
    }

    @Transactional
    public void deleteById(Long id) {
        repository.deleteById(id);
    }

    // --- helpers ---

    private static String computeContext(CreateKnowledgeRuleRequest request) {
        if (request.getModuleId() != null) return "module-" + request.getModuleId();
        if (request.getProductId() != null) return "product-" + request.getProductId();
        if (request.getClientId() != null) return "client-" + request.getClientId();
        return "org-" + request.getOrgId();
    }

    private static String toSupabaseOrgId(Long orgId) {
        return String.format("00000000-0000-0000-0000-%012d", orgId);
    }

    private List<KnowledgeChunk> buildChunks(List<String> chunks, KnowledgeRule rule,
                                              List<String> chunkIdAccumulator) {
        List<KnowledgeChunk> result = new ArrayList<>();
        String orgUuid = toSupabaseOrgId(rule.getOrgId());
        for (String chunkText : chunks) {
            String chunkId = "rule-chunk-" + UUID.randomUUID();
            chunkIdAccumulator.add(chunkId);
            float[] embedding = embeddingService.embed(chunkText);
            Map<String, Object> metadata = Map.of(
                "orgId", orgUuid,
                "context", rule.getContext() != null ? rule.getContext() : "",
                "source_type", "KNOWLEDGE_RULE"
            );
            result.add(new KnowledgeChunk(chunkId, chunkText, embedding, metadata));
        }
        return result;
    }

    private List<String> parseChunkIds(String chunkIds) {
        if (chunkIds == null || chunkIds.isBlank()) return Collections.emptyList();
        return Arrays.stream(chunkIds.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .collect(Collectors.toList());
    }

    private void audit(KnowledgeRule rule, String action) {
        RiskAuditLog log = new RiskAuditLog();
        log.setOrgId(rule.getOrgId());
        log.setAction(action);
        log.setEntityType("KnowledgeRule");
        log.setEntityId(rule.getId());
        log.setCreatedAt(LocalDateTime.now());
        log.setCreatedBy(rule.getCreatedBy());
        auditLogService.save(log);
    }
}
