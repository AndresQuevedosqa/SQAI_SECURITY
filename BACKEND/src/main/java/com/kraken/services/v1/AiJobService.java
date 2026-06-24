package com.kraken.services.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.enums.JobStatus;
import com.kraken.models.TestCaseRequest;
import com.kraken.repositories.TestCaseRequestRepository;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * F8 — Servicio que orquesta el procesamiento asíncrono de jobs AI.
 *
 * <p>Cuando el feature flag {@code ai.proxy.async-enabled} está {@code true},
 * el {@code AiProxyController} delega aquí: este servicio crea un registro
 * {@link TestCaseRequest} en estado PENDING y dispara la ejecución en background
 * vía {@link CompletableFuture#runAsync(Runnable, Executor)} usando el bean
 * {@code aiTaskExecutor} de {@link com.kraken.config.AiJobAsyncConfig}.
 *
 * <p>La ejecución real (llamada a n8n + parsing + persistencia del resultado)
 * sigue siendo responsabilidad de {@link AiProxyService} — este servicio solo
 * la envuelve en un flujo async + actualización de estado en la DB.
 *
 * <p>Q5: cuando el usuario cancela un job en RUNNING, este servicio NO interrumpe
 * el thread (Java no permite). En su lugar, marca el status como CANCELLED. Si
 * n8n responde después, el output se persiste igual para auditoría, pero el
 * status se mantiene CANCELLED.
 *
 * @see AiProxyService
 * @see com.kraken.config.AiJobAsyncConfig
 * @see JobStatus
 * @since F8 (2026-06)
 */
@Service
@RequiredArgsConstructor
public class AiJobService {

    private static final Logger logger = LoggerFactory.getLogger(AiJobService.class);

    private final TestCaseRequestRepository repository;
    private final AiProxyService aiProxyService;
    private final ObjectMapper objectMapper;

    @Qualifier("aiTaskExecutor")
    private final Executor aiTaskExecutor;

    /**
     * Crea un registro {@link TestCaseRequest} en estado PENDING y dispara el
     * procesamiento async. Devuelve inmediatamente el requestId — el caller
     * debe consultar el estado vía {@code GET /api/v1/ai/proxy/status/{requestId}}.
     *
     * <p>⚠️ Importante: este método NO está anotado con {@code @Transactional}
     * intencionalmente. Si lo estuviera, el {@code CompletableFuture.runAsync}
     * dispararía ANTES de que la transacción del submit commitee, y el async
     * task vería "job not found" al consultar la DB. El {@code save()} de
     * Spring Data JPA encierra su propia transacción interna y commitea de
     * inmediato, así que cuando llegamos al runAsync, el job ya está visible
     * desde cualquier otra conexión.
     *
     * @param payload payload original recibido por el controller
     * @param createdBy id del usuario autenticado
     * @param libraryApplicationId application id del usuario (puede ser null)
     * @return requestId UUID generado, único por job
     */
    public String submitJob(JsonNode payload, String createdBy, String libraryApplicationId) {
        String requestId = UUID.randomUUID().toString();

        TestCaseRequest job = buildPendingJob(requestId, payload, createdBy, libraryApplicationId);

        repository.save(job);
        logger.info("[F8] Job submitted: requestId={}, createdBy={}", requestId, createdBy);

        // Dispatch async — el caller no espera el resultado.
        CompletableFuture.runAsync(() -> executeJob(requestId, payload), aiTaskExecutor)
                .exceptionally(ex -> {
                    logger.error("[F8] Unhandled exception in async job {}: {}",
                            requestId, ex.getMessage(), ex);
                    return null;
                });

        return requestId;
    }

    /**
     * F8.6 — Variante multipart del submit async. El controller ya leyó los bytes
     * del archivo (el {@code MultipartFile} es request-scoped y no sobrevive al
     * thread async), así que aquí solo creamos el record PENDING y encolamos
     * {@link #executeMultipartJob} con los bytes + metadata + formFields necesarios
     * para reconstruir la llamada multipart a n8n en el thread del job.
     *
     * @param payload payload procesado (prompt/model/user_input/etc.)
     * @param formFields campos de texto que viajan como query params a n8n
     * @param fileBytes contenido del archivo ya leído a bytes
     * @param filename nombre original del archivo
     * @param contentType content-type del archivo (puede ser null)
     * @param createdBy id del usuario autenticado
     * @param libraryApplicationId application id del usuario (puede ser null)
     * @return requestId UUID generado, único por job
     * @since F8.6 (2026-06)
     */
    public String submitMultipartJob(JsonNode payload, Map<String, String> formFields,
            byte[] fileBytes, String filename, String contentType,
            String createdBy, String libraryApplicationId) {
        String requestId = UUID.randomUUID().toString();

        TestCaseRequest job = buildPendingJob(requestId, payload, createdBy, libraryApplicationId);

        repository.save(job);
        logger.info("[F8.6] Multipart job submitted: requestId={}, createdBy={}, file={}",
                requestId, createdBy, filename);

        // Dispatch async — el caller no espera el resultado.
        CompletableFuture.runAsync(
                () -> executeMultipartJob(requestId, payload, formFields, fileBytes, filename, contentType),
                aiTaskExecutor)
                .exceptionally(ex -> {
                    logger.error("[F8.6] Unhandled exception in async multipart job {}: {}",
                            requestId, ex.getMessage(), ex);
                    return null;
                });

        return requestId;
    }

    /**
     * Construye el record {@link TestCaseRequest} en estado PENDING a partir del
     * payload. Compartido por {@link #submitJob} y {@link #submitMultipartJob}.
     */
    private TestCaseRequest buildPendingJob(String requestId, JsonNode payload,
            String createdBy, String libraryApplicationId) {
        return TestCaseRequest.builder()
                .requestId(requestId)
                .prompt(getString(payload, "prompt"))
                .inputUser(getString(payload, "user_input", "userInput"))
                .fileText(getString(payload, "file_text", "fileText"))
                .modelUsed(emptyIfNull(getString(payload, "model")))
                .provider("")
                .promptTokens(0)
                .completionTokens(0)
                .totalTokens(0)
                .testCasesCount(0)
                .acceptedTestCases(0)
                .modifiedTestCases(0)
                .discardedTestCases(0)
                .createdBy(createdBy)
                .libraryApplicationId(libraryApplicationId)
                .status(JobStatus.PENDING.name())
                .build();
    }

    /**
     * Ejecuta el job: llama a n8n vía {@link AiProxyService#forward(JsonNode)},
     * actualiza el TestCaseRequest con el resultado.
     *
     * <p>Q5: respeta el estado CANCELLED — si el job fue cancelado mientras
     * estaba RUNNING, el output se persiste igual pero el status se mantiene
     * CANCELLED (auditoría completa).
     */
    @Transactional
    public void executeJob(String requestId, JsonNode payload) {
        runJob(requestId, () -> aiProxyService.forward(payload));
    }

    /**
     * F8.6 — Ejecución async del job multipart. Misma máquina de estados que
     * {@link #executeJob}, pero la llamada al upstream es la variante multipart
     * ({@link AiProxyService#forwardMultipartForAsyncJob}) con el archivo ya leído
     * a bytes en el controller.
     */
    @Transactional
    public void executeMultipartJob(String requestId, JsonNode payload, Map<String, String> formFields,
            byte[] fileBytes, String filename, String contentType) {
        runJob(requestId, () -> aiProxyService.forwardMultipartForAsyncJob(
                payload, formFields, fileBytes, filename, contentType));
    }

    /**
     * Núcleo compartido del ciclo de vida de un job async: PENDING → RUNNING, llama
     * al upstream vía {@code upstreamCall}, y finaliza COMPLETED/FAILED respetando
     * un eventual CANCELLED (Q5). Reusado por {@link #executeJob} (JSON) y
     * {@link #executeMultipartJob} (multipart F8.6).
     */
    private void runJob(String requestId, Supplier<ResponseEntity<JsonNode>> upstreamCall) {
        TestCaseRequest job = repository.findByRequestId(requestId).orElse(null);
        if (job == null) {
            logger.warn("[F8] runJob: job not found requestId={}, skip", requestId);
            return;
        }

        // Transition PENDING -> RUNNING
        job.setStatus(JobStatus.RUNNING.name());
        job.setStartedAt(LocalDateTime.now());
        repository.save(job);
        logger.debug("[F8] Job {} → RUNNING", requestId);

        // Call upstream (n8n). El timeout de RestTemplate ya es 30 min (AppConfig).
        ResponseEntity<JsonNode> response;
        try {
            response = upstreamCall.get();
        } catch (Exception ex) {
            logger.error("[F8] Job {} threw exception during n8n call: {}", requestId, ex.getMessage(), ex);
            finalizeAsFailed(job, "Unexpected error: " + ex.getMessage());
            return;
        }

        // Re-fetch the job in case status was changed (e.g., CANCELLED) while running.
        TestCaseRequest currentJob = repository.findByRequestId(requestId).orElse(job);
        boolean wasCancelled = JobStatus.CANCELLED.name().equals(currentJob.getStatus());

        if (response == null) {
            finalizeAsFailed(currentJob, "Upstream returned null response");
            return;
        }

        if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
            currentJob.setOutput(response.getBody().toString());
            currentJob.setError(null);
            // Q5: si fue cancelado, el output se persiste pero el status no cambia.
            if (!wasCancelled) {
                currentJob.setStatus(JobStatus.COMPLETED.name());
            }
        } else {
            String errorBody = response.getBody() != null ? response.getBody().toString() : "Empty body";
            currentJob.setError("Upstream status " + response.getStatusCode().value() + ": " + truncate(errorBody, 1900));
            if (!wasCancelled) {
                currentJob.setStatus(JobStatus.FAILED.name());
            }
        }

        currentJob.setCompletedAt(LocalDateTime.now());
        if (currentJob.getStartedAt() != null) {
            currentJob.setExecutionTimeMs(
                    Duration.between(currentJob.getStartedAt(), currentJob.getCompletedAt()).toMillis());
        }
        repository.save(currentJob);

        if (wasCancelled) {
            logger.info("[F8] Job {} finished but had been CANCELLED — output preserved for audit", requestId);
        } else {
            logger.info("[F8] Job {} → {} in {}ms", requestId, currentJob.getStatus(), currentJob.getExecutionTimeMs());
        }
    }

    /**
     * Busca un job por requestId. Útil para los endpoints de status/cancel.
     */
    public Optional<TestCaseRequest> findByRequestId(String requestId) {
        return repository.findByRequestId(requestId);
    }

    /**
     * Q4: marca un job como CANCELLED. El @Async task sigue ejecutando (no se
     * puede interrumpir threads en Java), pero al terminar respeta el estado
     * CANCELLED y NO sobrescribe el status (Q5).
     *
     * @return true si el job fue cancelado; false si ya estaba en estado terminal
     */
    @Transactional
    public boolean cancelJob(String requestId) {
        Optional<TestCaseRequest> opt = repository.findByRequestId(requestId);
        if (opt.isEmpty()) {
            return false;
        }
        TestCaseRequest job = opt.get();
        JobStatus current = JobStatus.fromStringOrLegacy(job.getStatus());
        if (current.isTerminal()) {
            logger.debug("[F8] Cannot cancel job {} — already in terminal state {}", requestId, current);
            return false;
        }
        job.setStatus(JobStatus.CANCELLED.name());
        job.setCancelledAt(LocalDateTime.now());
        repository.save(job);
        logger.info("[F8] Job {} → CANCELLED by user", requestId);
        return true;
    }

    // ============ helpers ============

    private void finalizeAsFailed(TestCaseRequest job, String errorMessage) {
        job.setStatus(JobStatus.FAILED.name());
        job.setError(truncate(errorMessage, 1900));
        job.setCompletedAt(LocalDateTime.now());
        if (job.getStartedAt() != null) {
            job.setExecutionTimeMs(
                    Duration.between(job.getStartedAt(), job.getCompletedAt()).toMillis());
        }
        repository.save(job);
        logger.warn("[F8] Job {} → FAILED: {}", job.getRequestId(), errorMessage);
    }

    private String getString(JsonNode node, String... keys) {
        if (node == null) return null;
        for (String k : keys) {
            JsonNode v = node.get(k);
            if (v != null && !v.isNull()) {
                return v.asText();
            }
        }
        return null;
    }

    private String emptyIfNull(String s) {
        return s == null ? "" : s;
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
