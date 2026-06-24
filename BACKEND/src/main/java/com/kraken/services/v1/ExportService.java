package com.kraken.services.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.projections.ExportHistoryProjection;
import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.dto.requests.v1.RetryExportRequestDTO;
import com.kraken.dto.responses.v1.ExportAuditItemResponseDTO;
import com.kraken.dto.responses.v1.ExportBatchResponseDTO;
import com.kraken.dto.responses.v1.ExportCaseResultResponseDTO;
import com.kraken.dto.responses.v1.ExportHistoryItemResponseDTO;
import com.kraken.dto.responses.v1.ExportStatusResponseDTO;
import com.kraken.enums.ProviderEnum;
import com.kraken.exceptions.IllegalOperationException;
import com.kraken.exceptions.PermissionException;
import com.kraken.exceptions.ProviderUnavailableException;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.ExportAuditLog;
import com.kraken.models.IntegrationConnection;
import com.kraken.models.TestCase;
import com.kraken.models.TestCaseExport;
import com.kraken.repositories.ExportAuditLogRepository;
import com.kraken.repositories.IntegrationConnectionRepository;
import com.kraken.repositories.TestCaseExportRepository;
import com.kraken.repositories.TestCaseRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * FEAT-06 B-18: Coordinador de exportación por lote.
 *
 * Orquesta: validación previa → validación de destino (con caché) →
 * export concurrente (pool N threads) → persistencia + lock (transaccional) →
 * audit log.
 */
@Service
@RequiredArgsConstructor
public class ExportService {

    private static final Logger logger = LoggerFactory.getLogger(ExportService.class);

    private final ExportValidationService exportValidationService;
    private final IntegrationConnectionRepository integrationConnectionRepository;
    private final TestCaseRepository testCaseRepository;
    private final TestCaseExportRepository testCaseExportRepository;
    private final ExportAuditLogRepository exportAuditLogRepository;
    private final CredentialService credentialService;
    private final DestinationValidationService destinationValidationService;
    private final ProviderAdapterFactory providerAdapterFactory;
    private final AuditLogService auditLogService;
    private final ExportNotificationService exportNotificationService;
    private final ExportRecordService exportRecordService;
    private final ObjectMapper objectMapper;

    @Value("${export.batch.concurrency:5}")
    private int concurrency;

    @Value("${export.batch.timeout-per-case-seconds:30}")
    private int timeoutPerCaseSeconds;

    @Value("${export.batch.total-timeout-minutes:5}")
    private int totalTimeoutMinutes;

    @Value("${export.batch.retry-on-timeout:false}")
    private boolean retryOnTimeout;

    // ──────────────────────────────────────────────────────────────────────
    // executeExport — lote principal
    // ──────────────────────────────────────────────────────────────────────

    @Transactional
    public ExportBatchResponseDTO executeExport(ExportTestCasesRequestDTO request,
                                                String userId,
                                                String orgId) {
        // 1. Validación previa (permisos, conexión activa, casos válidos y no locked)
        exportValidationService.validate(request);
        // Validación de cantidad máxima de casos (101+)
        if (request.getCases() != null && request.getCases().size() > 100) {
            throw new com.kraken.exceptions.TooManyCasesException("No se permite exportar más de 100 casos");
        }

        // 2. Conexión y credenciales
        IntegrationConnection connection = integrationConnectionRepository
            .findByIdAndOrganizationId(request.getConnectionId(), orgId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection not found"));

        String secret = credentialService.decrypt(connection.getEncryptedSecret(), connection.getIv());
        Credentials credentials = new Credentials(secret, connection.getEmail());

        // 3. Construir casos desde payload — sin acceso a BD, todo viene en el request
        List<TestCase> cases = request.getCases().stream()
            .map(this::toExportableTestCase)
            .toList();

        if (cases.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No test cases provided in request");
        }

        // Validate each case has a valid testAutomationId
        for (TestCase tc : cases) {
            if (tc.getTestAutomationId() == null || tc.getTestAutomationId().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Each test case must have a valid testAutomationId");
            }
        }

        // 4. Validación de destino (una sola vez, caché Caffeine)
        destinationValidationService.validateDestination(connection, request.getSprintOrFolder(), credentials);

        // 5. Adapter
        IProviderAdapter adapter = providerAdapterFactory.get(ProviderEnum.from(connection.getProvider()));
        String projectKeyOrName = resolveProjectKey(connection);

        // 6. Ejecución concurrente
        String batchId = UUID.randomUUID().toString();
        AtomicBoolean authFailed   = new AtomicBoolean(false);
        AtomicBoolean notified     = new AtomicBoolean(false);
        AtomicBoolean unavailable  = new AtomicBoolean(false);

        int poolSize = Math.max(1, Math.min(concurrency, cases.size()));
        ExecutorService executor = Executors.newFixedThreadPool(poolSize);
        List<Future<ExportCaseResultResponseDTO>> futures = new ArrayList<>();

        for (TestCase tc : cases) {
            futures.add(executor.submit(() -> {
                if (authFailed.get()) {
                    return skip(tc.getTestAutomationId(), "auth_failed_batch");
                }
                if (unavailable.get()) {
                    return skip(tc.getTestAutomationId(), "provider_unavailable_batch");
                }
                return exportSingleCase(tc, adapter, credentials, connection,
                    projectKeyOrName, request.getSprintOrFolder(),
                    batchId, userId, orgId, authFailed, notified, unavailable);
            }));
        }

        executor.shutdown();

        // 7. Recolectar resultados con timeout global para evitar espera acumulada por Future.
        List<ExportCaseResultResponseDTO> results = collectResults(executor, futures);

        // 8. Persistir resultados fuera de los workers para evitar contención de pool JDBC.
        persistBatchResults(results, connection, batchId, request.getSprintOrFolder(), userId, orgId);

        // 9. Registro de auditoría (único INSERT)
        long successCount = results.stream().filter(r -> "EXPORTED".equals(r.status())).count();
        long failedCount  = results.size() - successCount;
        String opStatus   = successCount == results.size() ? "SUCCESS"
                          : successCount == 0 ? "FAILED" : "PARTIAL";

        try {
            auditLogService.insertLog(batchId, userId, orgId, connection.getId(),
                request.getSprintOrFolder(), cases.size(),
                (int) successCount, (int) failedCount, opStatus, null);
        } catch (Exception ex) {
            logger.error("Failed to write audit log for batch {}", batchId, ex);
        }

        // Ensure no null/blank fields in response
        String safeBatchId = safeString(batchId);
        String safeOpStatus = safeString(opStatus);
        List<ExportCaseResultResponseDTO> safeResults = results == null ? List.of() : results;
        return new ExportBatchResponseDTO(safeBatchId, cases.size(),
            (int) successCount, (int) failedCount, safeOpStatus, safeResults);
    }

    // ──────────────────────────────────────────────────────────────────────
    // retryExport — reintento individual (H-15)
    // ──────────────────────────────────────────────────────────────────────

    @Transactional
    public ExportCaseResultResponseDTO retryExport(String testCaseId,
                                                   RetryExportRequestDTO request,
                                                   String userId,
                                                   String orgId) {
        // 1. Valida que el batch existe y pertenece a la org
        ExportAuditLog batch = exportAuditLogRepository
            .findByExecutionBatchId(request.getExecutionBatchId())
            .orElseThrow(() -> new ResourceNotFoundException(
                "Batch not found: " + request.getExecutionBatchId()));

        if (!batch.getOrganizationId().equals(orgId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Batch does not belong to organization");
        }

        // 2. Encuentra el registro previo del caso en ese batch
        List<TestCaseExport> previous = testCaseExportRepository
            .findByExecutionBatchIdAndOrganizationId(request.getExecutionBatchId(), orgId);

        if (previous.isEmpty()) {
            throw new ResourceNotFoundException(
                "No export record in batch " + request.getExecutionBatchId());
        }

        TestCaseExport lastRecord = previous.get(0);

        // 3. Sólo se puede reintentar si el estado previo es un error (no EXPORTED)
        if ("EXPORTED".equals(lastRecord.getExportStatus())) {
            throw new IllegalOperationException(
                "Case already exported successfully — cannot retry");
        }

        // 4. Conexión y credenciales
        IntegrationConnection connection = lastRecord.getConnection();
        String secret = credentialService.decrypt(connection.getEncryptedSecret(), connection.getIv());
        Credentials credentials = new Credentials(secret, connection.getEmail());

        // 5. Construir caso desde datos del request (no se consulta test_cases)

        TestCase tc = TestCase.builder()
            .testAutomationId(testCaseId)
            .attributes("{}")
            .steps("[]")
            .build();

        // 6. Ejecutar export
        IProviderAdapter adapter = providerAdapterFactory.get(ProviderEnum.from(connection.getProvider()));
        String projectKeyOrName = resolveProjectKey(connection);

        // Determine work item type for Azure DevOps — use "Issue" instead of "Test Case"
        String workItemType = isAzureDevOps(connection) ? "Issue" : null;

        ExportResult result = adapter.export(tc, credentials, connection.getBaseUrl(),
            projectKeyOrName, lastRecord.getSprintOrFolder(), workItemType);

        // 7. Persistir nuevo registro
        if ("EXPORTED".equals(result.status())) {
            exportRecordService.saveExported(result, connection,
                request.getExecutionBatchId(), lastRecord.getSprintOrFolder(), userId, orgId, testCaseId);
            return new ExportCaseResultResponseDTO(testCaseId, "EXPORTED",
                result.externalId(), result.externalUrl(), result.errorDetail(), result.providerCaseReference());
        }

        exportRecordService.saveFailed(result, connection,
            request.getExecutionBatchId(), lastRecord.getSprintOrFolder(), userId, orgId, testCaseId);
        return new ExportCaseResultResponseDTO(testCaseId, result.status(),
            null, null, result.errorDetail(), result.providerCaseReference());
    }

    // ──────────────────────────────────────────────────────────────────────
    // Privados
    // ──────────────────────────────────────────────────────────────────────

    private ExportCaseResultResponseDTO exportSingleCase(TestCase tc,
                                                         IProviderAdapter adapter,
                                                         Credentials credentials,
                                                         IntegrationConnection connection,
                                                         String projectKeyOrName,
                                                         String sprintOrFolder,
                                                         String batchId,
                                                         String userId,
                                                         String orgId,
                                                         AtomicBoolean authFailed,
                                                         AtomicBoolean notified,
                                                         AtomicBoolean unavailable) {
        // Determine work item type for Azure DevOps — use "Issue" instead of "Test Case"
        String workItemType = isAzureDevOps(connection) ? "Issue" : null;
        
        ExportResult result = adapter.export(tc, credentials,
            connection.getBaseUrl(), projectKeyOrName, sprintOrFolder, workItemType);

        // Optional single retry on timeout-like failures.
        if (retryOnTimeout && isTimeoutResult(result)) {
            ExportResult retried = adapter.export(tc, credentials,
                connection.getBaseUrl(), projectKeyOrName, sprintOrFolder, workItemType);
            result = retried;
        }

        String testCaseIdStr = tc.getTestAutomationId();
        if ("EXPORTED".equals(result.status())) {
            // Propagar errorDetail también en EXPORTED: el adapter lo usa como warning
            // (p.ej. "exported_without_fields:...") cuando el issue se creó sin algún
            // custom field. No cambia el operation_status (sigue contando como creado).
            return new ExportCaseResultResponseDTO(testCaseIdStr, "EXPORTED",
                safeString(result.externalId()), safeString(result.externalUrl()), safeString(result.errorDetail()), safeString(result.providerCaseReference()));
        }

        if ("EXPORT_FAILED_AUTH".equals(result.status())) {
            // Garantiza exactamente UNA notificacin por lote [H-16]
            if (!notified.getAndSet(true)) {
                try {
                    exportNotificationService.notifyAdmin(orgId, connection.getId());
                } catch (Exception ex) {
                    logger.warn("Could not notify admin for auth failure in connection {}", connection.getId(), ex);
                }
            }
            authFailed.set(true);
            return new ExportCaseResultResponseDTO(testCaseIdStr, "EXPORT_ERROR",
                "", "", safeString(result.errorDetail() != null ? result.errorDetail() : "auth_failed"), safeString(result.providerCaseReference()));
        }

        if (result.exception() instanceof ProviderUnavailableException) {
            unavailable.set(true);
        }

        return new ExportCaseResultResponseDTO(testCaseIdStr, safeString(result.status()),
            safeString(result.externalId()), safeString(result.externalUrl()), safeString(result.errorDetail()), safeString(result.providerCaseReference()));

    }

    private String safeString(String value) {
        return value == null ? "" : value;
    }

    @Transactional
    private void persistBatchResults(List<ExportCaseResultResponseDTO> results,
                                     IntegrationConnection connection,
                                     String batchId,
                                     String sprintOrFolder,
                                     String userId,
                                     String orgId) {
        for (ExportCaseResultResponseDTO item : results) {
            try {
                String testCaseIdStr = item.testCaseId();
                if ("EXPORTED".equals(item.status())) {
                    ExportResult success = new ExportResult(
                        "EXPORTED",
                        item.externalId(),
                        item.externalUrl(),
                        item.errorDetail(),
                        null,
                        item.providerCaseReference()
                    );
                    String exportId = exportRecordService.saveExported(success, connection,
                        batchId, sprintOrFolder, userId, orgId, testCaseIdStr);
                    continue;
                }

                if (shouldPersistFailure(item.errorDetail())) {
                    ExportResult failed = new ExportResult(
                        item.status(),
                        item.externalId(),
                        item.externalUrl(),
                        item.errorDetail(),
                        null,
                        item.providerCaseReference()
                    );
                    exportRecordService.saveFailed(failed, connection,
                        batchId, sprintOrFolder, userId, orgId, testCaseIdStr);
                }
            } catch (Exception ex) {
                logger.error("Failed to persist export result for case {}", item.testCaseId(), ex);
            }
        }
    }

    private TestCase toExportableTestCase(ExportTestCasesRequestDTO.ExportCasePayloadDTO payload) {
        try {
            String attributes = objectMapper.writeValueAsString(java.util.Map.of(
                "title", payload.getName(),
                "name", payload.getName(),
                "description", payload.getDescription(),
                "test_case_description", payload.getDescription()
            ));

            return TestCase.builder()
                .testAutomationId(String.valueOf(payload.getId()))
                .attributes(attributes)
                .steps("[]")
                .build();
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Unable to serialize export case payload for case " + payload.getId(), ex);
        }
    }

    private boolean shouldPersistFailure(String errorDetail) {
        if (errorDetail == null) {
            return true;
        }

        return !"auth_failed_batch".equals(errorDetail)
            && !"provider_unavailable_batch".equals(errorDetail);
    }

    private boolean isTimeoutResult(ExportResult result) {
        if (result == null) {
            return false;
        }

        if (result.exception() instanceof java.net.SocketTimeoutException
            || result.exception() instanceof java.net.http.HttpTimeoutException
            || result.exception() instanceof java.util.concurrent.TimeoutException) {
            return true;
        }

        String detail = result.errorDetail();
        return detail != null && detail.toLowerCase().contains("timeout");
    }

    private List<ExportCaseResultResponseDTO> collectResults(
            ExecutorService executor,
            List<Future<ExportCaseResultResponseDTO>> futures) {
        List<ExportCaseResultResponseDTO> results = new ArrayList<>();

        try {
            boolean completed = executor.awaitTermination(totalTimeoutMinutes, TimeUnit.MINUTES);
            if (!completed) {
                futures.forEach(f -> f.cancel(true));
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            futures.forEach(f -> f.cancel(true));
        }

        for (Future<ExportCaseResultResponseDTO> f : futures) {
            try {
                if (!f.isDone()) {
                    f.cancel(true);
                    results.add(new ExportCaseResultResponseDTO((String) null, "EXPORT_ERROR",
                        null, null, "timeout", null));
                    continue;
                }

                results.add(f.get(0, TimeUnit.SECONDS));
            } catch (java.util.concurrent.TimeoutException ex) {
                results.add(new ExportCaseResultResponseDTO((String) null, "EXPORT_ERROR",
                    null, null, "timeout", null));
            } catch (Exception ex) {
                results.add(new ExportCaseResultResponseDTO((String) null, "EXPORT_ERROR",
                    null, null, "execution_error", null));
            }
        }
        return results;
    }

    private ExportCaseResultResponseDTO skip(String testCaseId, String reason) {
        return new ExportCaseResultResponseDTO(testCaseId, "EXPORT_ERROR",
            null, null, reason, null);
    }

    private String resolveProjectKey(IntegrationConnection connection) {
        if ("jira".equalsIgnoreCase(connection.getProvider())) {
            return connection.getProjectKey() != null
                ? connection.getProjectKey()
                : connection.getProject();
        }
        return connection.getProject();
    }

    private boolean isAzureDevOps(IntegrationConnection connection) {
        return connection != null && connection.getProvider() != null 
            && "azure_devops".equalsIgnoreCase(connection.getProvider());
    }

    // ──────────────────────────────────────────────────────────────────────
    // B-20 read endpoints
    // ──────────────────────────────────────────────────────────────────────

    public Page<ExportHistoryItemResponseDTO> getExportHistory(String orgId,
                                                               String userId,
                                                               boolean includeAllOrganization,
                                                               int page,
                                                               int size) {
        Pageable pageable = buildPageable(page, size);

        Page<ExportHistoryProjection> page_ = includeAllOrganization
            ? testCaseExportRepository.findHistoryByOrganizationId(orgId, pageable)
            : testCaseExportRepository.findHistoryByOrganizationIdAndExportedBy(orgId, userId, pageable);

        return page_.map(p -> new ExportHistoryItemResponseDTO(
            p.getId() != null ? p.getId().toString() : null,
            p.getTestCaseId() != null ? p.getTestCaseId().toString() : null,
            p.getConnectionId(),
            p.getProvider(), p.getProject(), p.getEnvironment(),
            p.getSprintOrFolder(), p.getExternalId(), p.getExternalUrl(),
            p.getExportStatus(), p.getErrorDetail(), p.getExportDate(),
            p.getExecutionBatchId()
        ));
    }

    public List<ExportHistoryItemResponseDTO> getHistoryByBatch(String executionBatchId, String orgId) {
        return testCaseExportRepository
            .findHistoryByExecutionBatchIdAndOrganizationId(executionBatchId, orgId);
    }

    public Page<ExportAuditItemResponseDTO> getExportAudit(String orgId,
                                                           int page,
                                                           int size,
                                                           String operationStatus,
                                                           String provider,
                                                           LocalDateTime from,
                                                           LocalDateTime to) {
        Pageable pageable = buildPageable(page, size);

        AuditLogService.AuditLogFilters filters = new AuditLogService.AuditLogFilters(
            operationStatus,
            provider,
            from,
            to
        );

        return auditLogService.findByOrgId(orgId, filters, pageable).map(this::toAuditItem);
    }

    public ExportStatusResponseDTO getExportStatus(String testCaseId,
                                                   String orgId,
                                                   int page,
                                                   int size) {
        // Step 1: check global existence (no org filter) — returns 404 if truly missing
        testCaseRepository.findById(testCaseId)
            .orElseThrow(() -> new ResourceNotFoundException("Test case not found: " + testCaseId));

        // Step 2: check org ownership — return 403 with non-descriptive message (security-by-obscurity)
        TestCase testCase = testCaseRepository.findAllByIdsAndOrgId(List.of(testCaseId), orgId).stream()
            .findFirst()
            .orElseThrow(() -> new PermissionException("Test case not found: " + testCaseId));

        Pageable pageable = buildPageable(page, size);
        Page<ExportHistoryItemResponseDTO> history = testCaseExportRepository
            .findHistoryByTestCaseIdAndOrganizationId(testCaseId, orgId, pageable);

        return new ExportStatusResponseDTO(testCase.getLocked(), testCase.isReady(), history);
    }

    private Pageable buildPageable(int page, int size) {
        int normalizedPage = Math.max(page, 0);
        int normalizedSize = Math.max(1, Math.min(size, 100));
        return PageRequest.of(normalizedPage, normalizedSize);
    }

    private ExportAuditItemResponseDTO toAuditItem(ExportAuditLog item) {
        IntegrationConnection connection = item.getConnection();
         String username = "unknown";
        
        // Obtener el username del objeto User si está disponible (lazy loaded)
        if (item.getUser() != null) {
            username = item.getUser().getUsername() != null ? item.getUser().getUsername() : "unknown";
        }
        return new ExportAuditItemResponseDTO(
            item.getId(),
            item.getTimestamp(),
            item.getUserId(),
            username,
            item.getOrganizationId(),
            connection != null ? connection.getId() : null,
            connection != null ? connection.getProvider() : null,
            connection != null ? connection.getProject() : null,
            connection != null ? connection.getEnvironment() : null,
            item.getSprintOrFolder(),
            item.getCasesCount(),
            item.getCasesSuccess(),
            item.getCasesFailed(),
            item.getOperationStatus(),
            item.getExecutionBatchId(),
            item.getErrorCode()
        );
    }
}
