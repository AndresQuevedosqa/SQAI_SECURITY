package com.sqai.krakenassistant.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sqai.krakenassistant.adapter.AiBackendAdapter;
import com.sqai.krakenassistant.adapter.AiResponse;
import com.sqai.krakenassistant.dto.*;
import com.sqai.krakenassistant.entity.*;
import com.sqai.krakenassistant.matcher.ActionMatcherService;
import com.sqai.krakenassistant.matcher.MappingResult;
import com.sqai.krakenassistant.repository.KrakenActionCatalogRepository;
import com.sqai.krakenassistant.repository.KrakenAssistantAuditRepository;
import com.sqai.krakenassistant.repository.KrakenAssistantJobRepository;
import com.sqai.krakenassistant.resolver.UuidIdResolver;
import com.sqai.krakenassistant.security.SensitiveDataMasker;
import com.kraken.models.User;
import com.kraken.utilities.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class KrakenAssistantService {

    private static final Logger log = LoggerFactory.getLogger(KrakenAssistantService.class);
    private static final String POLLING_BASE = "/api/v1/automations/ai-assistant/jobs/";

    private final SecurityUtils securityUtils;
    private final SensitiveDataMasker masker;
    private final CaseValidator caseValidator;
    private final KrakenAssistantJobRepository jobRepo;
    private final KrakenAssistantAuditRepository auditRepo;
    private final KrakenActionCatalogRepository catalogRepo;
    private final ActionMatcherService matcherService;
    private final AiBackendAdapter aiAdapter;
    private final UuidIdResolver uuidIdResolver;
    private final ThreadPoolTaskExecutor threadPool;
    private final ObjectMapper objectMapper;

    @Value("${kraken-assistant.polling.interval-ms:2000}")
    private int pollingIntervalMs;

    public KrakenAssistantService(
            SecurityUtils securityUtils,
            SensitiveDataMasker masker,
            CaseValidator caseValidator,
            KrakenAssistantJobRepository jobRepo,
            KrakenAssistantAuditRepository auditRepo,
            KrakenActionCatalogRepository catalogRepo,
            ActionMatcherService matcherService,
            AiBackendAdapter aiAdapter,
            UuidIdResolver uuidIdResolver,
            @Qualifier("krakenAssistantThreadPool") ThreadPoolTaskExecutor threadPool,
            ObjectMapper objectMapper) {
        this.securityUtils = securityUtils;
        this.masker = masker;
        this.caseValidator = caseValidator;
        this.jobRepo = jobRepo;
        this.auditRepo = auditRepo;
        this.catalogRepo = catalogRepo;
        this.matcherService = matcherService;
        this.aiAdapter = aiAdapter;
        this.uuidIdResolver = uuidIdResolver;
        this.threadPool = threadPool;
        this.objectMapper = objectMapper;
    }

    // ── BE-15: createJob (síncrono) ─────────────────────────────────────────

    @Transactional
    public JobAcceptedResponse createJob(CreateJobRequest request) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String userId   = currentUser.getId();
        String orgId    = currentUser.getDefaultOrganization().getId();

        // 1. Enmascarar antes de cualquier persistencia (D-T-G)
        var maskingResult = masker.mask(request.getInputText());
        if (maskingResult.isUnprocessable()) {
            persistAuditForMaskingFailure(userId, orgId, null);
            throw new KrakenAiException("KRAKEN_AI_005_MASKING_UNPROCESSABLE",
                    HttpStatus.BAD_REQUEST, "Input contains unprocessable sensitive data");
        }

        // 2. Resolver UUID público → BIGINT interno (D-T-J) — null si no viene
        Long testCaseInternalId = caseValidator.resolveAndValidate(request.getTestCaseId(), orgId);

        // 3. Crear job IN_PROGRESS
        KrakenAssistantJob job = new KrakenAssistantJob();
        job.setJobId(UUID.randomUUID().toString());
        job.setUserId(userId);
        job.setOrganizationId(orgId);
        job.setTestCaseId(testCaseInternalId);
        job.setInputType(request.getInputType());
        job.setInputTextMasked(maskingResult.getMaskedText());
        job.setMaskingApplied(maskingResult.isWasApplied());
        job.setSource(request.getSource());
        job.setStatus(JobStatus.IN_PROGRESS);
        jobRepo.save(job);

        // 4. Encolar procesamiento asíncrono DESPUÉS del commit (evita race condition:
        //    processJob corre en otro thread y no vería la fila si la tx aún no commitó)
        String jobId = job.getJobId();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                threadPool.execute(() -> processJob(jobId));
            }
        });

        return new JobAcceptedResponse(
                job.getJobId(),
                Instant.now(),
                POLLING_BASE + job.getJobId()
        );
    }

    // ── BE-16: processJob (asíncrono — corre en krakenAssistantThreadPool) ──

    public void processJob(String jobId) {
        KrakenAssistantJob job = jobRepo.findById(jobId).orElse(null);
        if (job == null || job.getStatus() != JobStatus.IN_PROGRESS) return;

        job.setStartedAt(Instant.now());
        jobRepo.save(job);
        long startMs = System.currentTimeMillis();

        try {
            // 1. Llamar al LLM
            AiResponse aiResponse = aiAdapter.generateSteps(
                    job.getInputTextMasked(),
                    job.getInputType().name()
            );

            // 2. Respuesta nula → JSON inválido; vacía → IA no pudo procesar el input
            if (aiResponse.getSteps() == null) {
                failJob(job, "KRAKEN_AI_004_AI_INVALID_RESPONSE", "ai_invalid_response",
                        aiResponse.getRaw(), System.currentTimeMillis() - startMs);
                return;
            }
            if (aiResponse.getSteps().isEmpty()) {
                failJob(job, "KRAKEN_AI_010_UNAUTOMATABLE_INPUT", "unautomatable_input",
                        aiResponse.getRaw(), System.currentTimeMillis() - startMs);
                return;
            }

            // 3. Mapear contra catálogo (usa cache Caffeine D-T-E)
            List<KrakenActionCatalog> catalog = catalogRepo.findAllByActiveTrue();
            MappingResult mapping = matcherService.match(aiResponse.getSteps(), catalog);

            // 4. Edge case (A3.2): cero mapped Y cero ambiguous → sin cobertura
            if (mapping.getMappedCount() == 0 && mapping.getAmbiguousCount() == 0) {
                failJob(job, "KRAKEN_AI_009_NO_CATALOG_MATCH", "no_catalog_match",
                        aiResponse.getRaw(), System.currentTimeMillis() - startMs);
                return;
            }

            JobResult result = (mapping.getUnmappedCount() > 0 || mapping.getAmbiguousCount() > 0)
                    ? JobResult.PARTIAL : JobResult.SUCCESS;

            // 5. Persistir auditoría
            KrakenAssistantAudit audit = buildAudit(job, aiResponse.getRaw(), result, null,
                    mapping, System.currentTimeMillis() - startMs);
            auditRepo.save(audit);

            // 6. Actualizar job a COMPLETED
            job.setStatus(JobStatus.COMPLETED);
            job.setResult(result);
            job.setResultJson(serializeSteps(mapping.getSteps()));
            job.setAuditId(audit.getAuditId());
            job.setCompletedAt(Instant.now());
            jobRepo.save(job);

        } catch (KrakenAiException e) {
            String cause = mapErrorCodeToCause(e.getErrorCode());
            failJob(job, e.getErrorCode(), cause, null, System.currentTimeMillis() - startMs);
        } catch (Exception e) {
            log.error("Unexpected error processing job {}", jobId, e);
            failJob(job, "KRAKEN_AI_999_INTERNAL", "internal_error",
                    e.getClass().getSimpleName(), System.currentTimeMillis() - startMs);
        }
    }

    // ── BE-17a: failJob ─────────────────────────────────────────────────────

    public void failJob(KrakenAssistantJob job, String errorCode, String cause,
                        String rawResponse, long durationMs) {
        try {
            KrakenAssistantAudit audit = buildAudit(job, rawResponse, JobResult.ERROR, cause,
                    null, durationMs);
            auditRepo.save(audit);

            job.setStatus(JobStatus.FAILED);
            job.setErrorCode(errorCode);
            job.setAuditId(audit.getAuditId());
            job.setCompletedAt(Instant.now());
            jobRepo.save(job);
        } catch (Exception ex) {
            log.error("Failed to persist failure for job {}: {}", job.getJobId(), ex.getMessage(), ex);
        }
    }

    // ── BE-17b: getJobStatus (con traducción BIGINT→UUID) ───────────────────

    @Transactional(readOnly = true)
    public JobStatusResponse getJobStatus(String jobId) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String orgId = currentUser.getDefaultOrganization().getId();

        KrakenAssistantJob job = jobRepo.findById(jobId).orElse(null);
        if (job == null) {
            throw new KrakenAiException("KRAKEN_AI_013_JOB_NOT_FOUND",
                    HttpStatus.NOT_FOUND, "Job not found");
        }

        // Cross-org: 404 deliberado, no 403 (no leak) — D-T-O
        if (!orgId.equals(job.getOrganizationId())) {
            persistCrossOrgAudit(currentUser.getId(), orgId);
            throw new KrakenAiException("KRAKEN_AI_013_JOB_NOT_FOUND",
                    HttpStatus.NOT_FOUND, "Job not found");
        }

        // Traducción inversa BIGINT → UUID público (D-T-J)
        String publicTestCaseId = uuidIdResolver.toPublic(job.getTestCaseId());

        return buildStatusResponse(job, publicTestCaseId);
    }

    // ── Helpers privados ────────────────────────────────────────────────────

    private JobStatusResponse buildStatusResponse(KrakenAssistantJob job, String publicTestCaseId) {
        JobStatusResponse resp = new JobStatusResponse();
        resp.setJobId(job.getJobId());
        resp.setStatus(job.getStatus().name());
        resp.setCreatedAt(job.getCreatedAt());

        switch (job.getStatus()) {
            case IN_PROGRESS -> {
                // solo job_id, status, created_at
            }
            case COMPLETED -> {
                resp.setResult(job.getResult() != null ? job.getResult().name() : null);
                resp.setInputType(job.getInputType());
                resp.setAuditId(job.getAuditId());
                resp.setTestCaseId(publicTestCaseId);
                resp.setMaskingApplied(job.isMaskingApplied());
                resp.setSteps(deserializeSteps(job.getResultJson()));
                if (resp.getSteps() != null) {
                    long mapped    = resp.getSteps().stream().filter(s -> s.getStatus() == StepStatus.MAPPED).count();
                    long ambiguous = resp.getSteps().stream().filter(s -> s.getStatus() == StepStatus.AMBIGUOUS).count();
                    long unmapped  = resp.getSteps().stream().filter(s -> s.getStatus() == StepStatus.UNMAPPED).count();
                    resp.setMappedCount((int) mapped);
                    resp.setAmbiguousCount((int) ambiguous);
                    resp.setUnmappedCount((int) unmapped);
                }
                resp.setCompletedAt(job.getCompletedAt());
            }
            case FAILED -> {
                KrakenAiErrorResponse error = new KrakenAiErrorResponse(
                        job.getErrorCode(),
                        resolveErrorMessage(job.getErrorCode()),
                        resolveUserAction(job.getErrorCode()),
                        job.getJobId()
                );
                resp.setError(error);
                resp.setFailedAt(job.getCompletedAt());
            }
        }
        return resp;
    }

    private KrakenAssistantAudit buildAudit(KrakenAssistantJob job, String rawResponse,
                                             JobResult result, String cause,
                                             MappingResult mapping, long durationMs) {
        KrakenAssistantAudit audit = new KrakenAssistantAudit();
        audit.setAuditId(UUID.randomUUID().toString());
        audit.setUserId(job.getUserId());
        audit.setOrganizationId(job.getOrganizationId());
        audit.setTestCaseId(job.getTestCaseId());
        audit.setPromptMasked(job.getInputTextMasked() != null ? job.getInputTextMasked() : "");
        audit.setAiResponseRaw(rawResponse);
        audit.setResult(result);
        audit.setCause(cause);
        audit.setMaskingApplied(job.isMaskingApplied());
        audit.setDurationMs((int) Math.min(durationMs, Integer.MAX_VALUE));
        if (mapping != null) {
            audit.setMappedStepsCount(mapping.getMappedCount());
            audit.setAmbiguousStepsCount(mapping.getAmbiguousCount());
            audit.setUnmappedStepsCount(mapping.getUnmappedCount());
        }
        return audit;
    }

    private void persistAuditForMaskingFailure(String userId, String orgId, Long testCaseId) {
        try {
            KrakenAssistantAudit audit = new KrakenAssistantAudit();
            audit.setAuditId(UUID.randomUUID().toString());
            audit.setUserId(userId);
            audit.setOrganizationId(orgId);
            audit.setTestCaseId(testCaseId);
            audit.setPromptMasked("");
            audit.setResult(JobResult.ERROR);
            audit.setCause("masking_unprocessable");
            audit.setMaskingApplied(true);
            auditRepo.save(audit);
        } catch (Exception ex) {
            log.warn("Could not persist masking audit: {}", ex.getMessage());
        }
    }

    private void persistCrossOrgAudit(String userId, String orgId) {
        try {
            KrakenAssistantAudit audit = new KrakenAssistantAudit();
            audit.setAuditId(UUID.randomUUID().toString());
            audit.setUserId(userId);
            audit.setOrganizationId(orgId);
            audit.setPromptMasked("");
            audit.setResult(JobResult.ERROR);
            audit.setCause("cross_org_attempt");
            auditRepo.save(audit);
        } catch (Exception ex) {
            log.warn("Could not persist cross-org audit: {}", ex.getMessage());
        }
    }

    private String serializeSteps(List<GeneratedStep> steps) {
        try {
            return objectMapper.writeValueAsString(steps);
        } catch (Exception e) {
            log.error("Failed to serialize steps", e);
            return "[]";
        }
    }

    private List<GeneratedStep> deserializeSteps(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<GeneratedStep>>() {});
        } catch (Exception e) {
            log.warn("Failed to deserialize steps from result_json: {}", e.getMessage());
            return List.of();
        }
    }

    private String mapErrorCodeToCause(String errorCode) {
        if (errorCode == null) return "internal_error";
        return switch (errorCode) {
            case "KRAKEN_AI_007_AI_TIMEOUT"          -> "ai_timeout";
            case "KRAKEN_AI_008_INTEGRATION_ERROR"   -> "ai_integration_error";
            case "KRAKEN_AI_004_AI_INVALID_RESPONSE" -> "ai_invalid_response";
            case "KRAKEN_AI_009_NO_CATALOG_MATCH"    -> "no_catalog_match";
            case "KRAKEN_AI_010_UNAUTOMATABLE_INPUT" -> "unautomatable_input";
            default                                   -> "internal_error";
        };
    }

    private String resolveErrorMessage(String errorCode) {
        if (errorCode == null) return "Error inesperado.";
        return switch (errorCode) {
            case "KRAKEN_AI_007_AI_TIMEOUT"          -> "No fue posible generar los pasos en este momento. Intenta nuevamente.";
            case "KRAKEN_AI_008_INTEGRATION_ERROR"   -> "Error de comunicación con el asistente IA.";
            case "KRAKEN_AI_004_AI_INVALID_RESPONSE" -> "El asistente IA devolvió una respuesta inválida.";
            case "KRAKEN_AI_009_NO_CATALOG_MATCH"    -> "No se encontraron acciones en el catálogo para este escenario.";
            case "KRAKEN_AI_010_UNAUTOMATABLE_INPUT" -> "El asistente no pudo generar pasos para este escenario. Asegúrate de que el input describe un flujo de usuario concreto.";
            default                                   -> "Error inesperado. Contacta al administrador.";
        };
    }

    private String resolveUserAction(String errorCode) {
        if (errorCode == null) return "CONTACT_ADMIN";
        return switch (errorCode) {
            case "KRAKEN_AI_007_AI_TIMEOUT",
                 "KRAKEN_AI_008_INTEGRATION_ERROR"   -> "RETRY_MANUAL";
            case "KRAKEN_AI_010_UNAUTOMATABLE_INPUT" -> "EDIT_INPUT";
            case "KRAKEN_AI_009_NO_CATALOG_MATCH"    -> "CONTACT_ADMIN";
            default                                   -> "CONTACT_ADMIN";
        };
    }
}
