package com.performance.scriptsPerformance.service;

import com.kraken.repositories.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.performance.scriptsPerformance.dto.ExecutionComparisonDto;
import com.performance.scriptsPerformance.dto.CollectionExecutionResultDto;
import com.performance.scriptsPerformance.dto.ExecutionRequestSnapshotDto;
import com.performance.scriptsPerformance.dto.ExecutionVariableSnapshotDto;
import com.performance.scriptsPerformance.dto.InitiateCollectionExecutionDto;
import com.performance.scriptsPerformance.dto.ExecutionProgressDto;
import com.performance.scriptsPerformance.dto.InitiateExecutionDto;
import com.performance.scriptsPerformance.dto.PerformanceExecutionDto;
import com.performance.scriptsPerformance.dto.PerformanceExecutionResultDto;
import com.performance.scriptsPerformance.dto.ScriptExecutionSyncResponseDto;
import com.performance.scriptsPerformance.dto.ScriptExecutionHistoryDto;
import com.performance.scriptsPerformance.dto.SmokeTestReportDto;
import com.performance.scriptsPerformance.engine.PerformanceEngine;
import com.performance.scriptsPerformance.entity.PerformanceExecution;
import com.performance.scriptsPerformance.entity.PerformanceExecutionResult;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.entity.PerformanceScriptAssertion;
import com.performance.scriptsPerformance.entity.PerformanceScriptExtractor;
import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import com.performance.scriptsPerformance.entity.PerformanceScriptVariable;
import com.performance.scriptsPerformance.enums.ExecutionStatus;
import com.performance.scriptsPerformance.enums.ScriptStatus;
import com.performance.scriptsPerformance.exception.ExecutionNotCancellableException;
import com.performance.scriptsPerformance.exception.ExecutionNotFoundException;
import com.performance.scriptsPerformance.exception.ScriptNotFoundException;
import com.performance.scriptsPerformance.exception.ScriptValidationException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceEnvironmentRepository;
import com.performance.scriptsPerformance.repository.PerformanceExecutionRepository;
import com.performance.scriptsPerformance.repository.PerformanceExecutionResultRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptAssertionRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptExtractorRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptVariableRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Servicio de orquestación de ejecuciones de scripts de performance.
 * Gestiona el ciclo de vida de la ejecución: En cola → Ejecutando → Completada/Fallida.
 * La ejecución real se delega al motor (PerformanceEngine).
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceExecutionService {

    private final PerformanceExecutionRepository executionRepository;
    private final PerformanceExecutionResultRepository resultRepository;
    private final PerformanceEnvironmentRepository environmentRepository;
    private final PerformanceScriptRepository scriptRepository;
    private final PerformanceScriptStepRepository stepRepository;
    private final PerformanceScriptAssertionRepository assertionRepository;
    private final PerformanceScriptExtractorRepository extractorRepository;
    private final PerformanceScriptVariableRepository variableRepository;
    private final PerformanceSecretService secretService;
    private final PerformanceEngine performanceEngine;
    private final ObjectMapper objectMapper;
    private final UserRepository userRepository;

    /**
     * Inicia la ejecución de un script.
    * Valida que el script no esté archivado y que no haya secretos expirados.
     * Crea el registro de ejecución en estado EN_COLA y delega al motor.
     *
     * @param dto datos de la ejecución a iniciar
     * @param organizationId ID de la organización actual
     * @param currentUserId ID del usuario que inicia la ejecución
     * @return PerformanceExecutionDto con el estado inicial EN_COLA
     */
    public PerformanceExecutionDto initiateExecution(InitiateExecutionDto dto,
                                                     String organizationId,
                                                     String currentUserId) {

        // Validar que el script existe y pertenece a la organización
        PerformanceScript script = scriptRepository.findActiveById(dto.getScriptId())
                .orElseThrow(() -> new ScriptNotFoundException(dto.getScriptId()));

        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, dto.getScriptId());
        }

        // Permitir ejecución en DRAFT y LISTO; bloquear scripts archivados.
        if (script.getStatus() == ScriptStatus.ARCHIVADO) {
            throw new ScriptValidationException("No se puede ejecutar un script archivado");
        }

        // Validación funcional: para ejecutar (normal o smoke) debe existir al menos un request habilitado.
        if (stepRepository.findEnabledStepsByScriptId(organizationId, script.getId()).isEmpty()) {
            throw new ScriptValidationException("Debe existir al menos un request en el script para poder ejecutarlo");
        }

        // RN-12: Valida que el motor está disponible
        if (!performanceEngine.isAvailable()) {
            throw new IllegalStateException("Motor de ejecución no disponible en este momento");
        }

        // Resolver environmentId sin bloquear la ejecucion.
        // Prioridad: request valido -> script valido -> null.
        String resolvedEnvironmentId = resolveExecutionEnvironmentId(dto.getEnvironmentId(), script.getEnvironmentId(), organizationId);

        // Crear registro de ejecución en estado EN_COLA
        PerformanceExecution execution = PerformanceExecution.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(dto.getScriptId())
                .organizationId(organizationId)
            .environmentId(resolvedEnvironmentId)
                .status(ExecutionStatus.EN_COLA)
                .executionMode(dto.getExecutionMode())
                .label(dto.getLabel())
                .isSaved(false)
                .totalRequests(0L)
                .totalErrors(0L)
                .triggeredBy(currentUserId)
                .createdBy(currentUserId)
                .build();

        execution = executionRepository.save(execution);

        // Delegar al motor asyncrónicamente
        try {
                performanceEngine.startExecution(script, execution, dto.getExecutionMode(), dto.getStepId());
            log.info("Ejecución iniciada: {} para script {} en modo {}",
                    execution.getId(), dto.getScriptId(), dto.getExecutionMode());
        } catch (Exception e) {
            // Si el motor falla al iniciar, marcar la ejecución como FALLIDA
            execution.setStatus(ExecutionStatus.FALLIDA);
            executionRepository.save(execution);
            log.error("Error al iniciar ejecución {} en el motor: {}", execution.getId(), e.getMessage(), e);
            throw new RuntimeException("Error iniciando el motor de ejecución: " + e.getMessage(), e);
        }

        PerformanceExecutionDto response = PerformanceExecutionDto.fromEntity(execution);
        enrichExecutionPreview(response, script, dto.getStepId(), organizationId);
        return response;
    }

    /**
     * Ejecuta un step individual de forma SÍNCRONA.
     * La ejecución bloquea hasta que el step complete, retornando el resultado real.
     * NO retorna 202 "Pendiente" - siempre retorna el resultado actual de la ejecución.
     */
    public PerformanceExecutionResultDto executeSingleStepAndWait(InitiateExecutionDto dto,
                                                                  String organizationId,
                                                                  String currentUserId) {
        // initiateExecution() ahora bloquea hasta que la ejecución remote complete
        PerformanceExecutionDto execution = initiateExecution(dto, organizationId, currentUserId);
        String executionId = execution.getId();

        // Los resultados ya están persistidos en DB, simplemente obtenerlos
        List<PerformanceExecutionResult> results = resultRepository.findByExecutionIdOrderByStepOrder(executionId);
        
        if (!results.isEmpty()) {
            PerformanceExecutionResultDto result = PerformanceExecutionResultDto.fromEntity(results.get(0));
            log.info("Step ejecutado síncronamente: {} → status {}", dto.getStepId(), result.getResponseStatusCode());
            return result;
        }

        // Si no hay resultados (ejecución fallida antes de hacer request), construir respuesta vacía
        PerformanceScriptStep step = stepRepository.findActiveById(dto.getStepId())
            .filter(item -> item.getOrganizationId().equals(organizationId) && item.getScriptId().equals(dto.getScriptId()))
            .orElse(null);

        log.error("No se encontraron resultados para step ejecutado: {}", executionId);

        return PerformanceExecutionResultDto.builder()
            .id(null)
            .executionId(executionId)
            .stepId(dto.getStepId())
            .stepOrder(step != null ? step.getStepOrder() : null)
            .requestMethod(step != null ? step.getMethod() : null)
            .requestUrl(step != null ? step.getPath() : null)
            .responseStatusCode(500)
            .responseTimeMs(null)
            .responseHeadersJson(null)
            .responseBody(null)
            .assertionResultsJson(null)
            .isSuccess(false)
            .errorMessage("Ejecución completó pero no generó resultados")
            .createdAt(null)
            .build();
    }

    /**
     * Ejecuta un script completo de forma SÍNCRONA.
     * La ejecución bloquea hasta que TODOS los steps se completen, retornando resultados reales.
     * NO retorna 202 "Pendiente" - siempre retorna el resultado actual de la ejecución.
     */
    public ScriptExecutionSyncResponseDto executeScriptAndWait(InitiateExecutionDto dto,
                                                               String organizationId,
                                                               String currentUserId) {
        // initiateExecution() ahora bloquea hasta que la ejecución remota complete
        PerformanceExecutionDto execution = initiateExecution(dto, organizationId, currentUserId);
        String executionId = execution.getId();

        // Los resultados ya están persistidos en DB, simplemente obtenerlos
        PerformanceExecution persisted = executionRepository.findActiveById(executionId)
            .orElseThrow(() -> new ExecutionNotFoundException(executionId));

        List<PerformanceExecutionResultDto> results = resultRepository.findByExecutionIdOrderByStepOrder(executionId)
            .stream()
            .map(PerformanceExecutionResultDto::fromEntity)
            .toList();

        Integer resolvedStatusCode = resolveScriptExecutionStatusCode(results, persisted.getStatus());
        long totalRequests = persisted.getTotalRequests() != null && persisted.getTotalRequests() > 0
            ? persisted.getTotalRequests()
            : (long) results.size();
        long totalErrors = persisted.getTotalErrors() != null
            ? persisted.getTotalErrors()
            : results.stream().filter(result -> Boolean.FALSE.equals(result.getIsSuccess())).count();

        log.info("Script ejecutado síncronamente: {} → {} requests, {} errores, status {}",
            dto.getScriptId(), totalRequests, totalErrors, resolvedStatusCode);

        return ScriptExecutionSyncResponseDto.builder()
            .executionId(persisted.getId())
            .scriptId(persisted.getScriptId())
            .statusCode(resolvedStatusCode)
            .success(persisted.getStatus() == ExecutionStatus.COMPLETADA)
            .totalRequests(totalRequests)
            .totalErrors(totalErrors)
            .requests(results)
            .build();
    }

    private void enrichExecutionPreview(PerformanceExecutionDto response,
                                        PerformanceScript script,
                                        String stepId,
                                        String organizationId) {
        if (stepId == null || stepId.isBlank()) {
            return;
        }

        PerformanceScriptStep step = stepRepository.findActiveById(stepId)
                .filter(item -> item.getScriptId().equals(script.getId()) && item.getOrganizationId().equals(organizationId))
                .orElse(null);

        if (step == null) {
            log.warn("No se pudo construir preview de request para stepId {}", stepId);
            return;
        }

        List<PerformanceScriptAssertion> assertions = assertionRepository.findBySourceStepId(stepId);
        List<PerformanceScriptExtractor> extractors = extractorRepository.findBySourceStepId(stepId);
        List<PerformanceScriptVariable> variables = variableRepository
                .findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(script.getId(), organizationId);

        response.setRequest(buildRequestSnapshot(script, step, assertions, extractors, variables));
        response.setVariables(buildVariableSnapshot(variables));
        response.setDataFiles(List.of());
    }

    private ExecutionRequestSnapshotDto buildRequestSnapshot(PerformanceScript script,
                                                             PerformanceScriptStep step,
                                                             List<PerformanceScriptAssertion> assertions,
                                     List<PerformanceScriptExtractor> extractors,
                                     List<PerformanceScriptVariable> variables) {
        Map<String, String> variableValues = buildVariableValueMap(step.getId(), variables);

        return ExecutionRequestSnapshotDto.builder()
                .id(step.getId())
                .requestOrder(step.getStepOrder())
                .name(step.getName())
                .protocol(resolveProtocol(script, step))
                .method(step.getMethod())
            .url(resolvePreviewTemplate(step.getPath(), variableValues))
                .headers(parseJsonMap(step.getHeadersJson()))
            .body(resolvePreviewTemplate(step.getBody(), variableValues))
                .bodyType(step.getBodyType())
                .params(parseJsonMap(step.getQueryParamsJson()))
                .assertions(buildAssertionSnapshot(assertions))
                .thinkTimeMs(null)
                .extractors(buildExtractorSnapshot(extractors))
                .build();
    }

    private List<ExecutionRequestSnapshotDto.AssertionSnapshotDto> buildAssertionSnapshot(List<PerformanceScriptAssertion> assertions) {
        if (assertions == null || assertions.isEmpty()) {
            return List.of();
        }

        return assertions.stream()
                .map(assertion -> ExecutionRequestSnapshotDto.AssertionSnapshotDto.builder()
                        .type(toSnakeCase(assertion.getAssertionType()))
                        .value(assertion.getExpectedValue() != null ? assertion.getExpectedValue() : assertion.getExpression())
                        .build())
                .toList();
    }

    private List<ExecutionRequestSnapshotDto.ExtractorSnapshotDto> buildExtractorSnapshot(List<PerformanceScriptExtractor> extractors) {
        if (extractors == null || extractors.isEmpty()) {
            return List.of();
        }

        return extractors.stream()
                .map(extractor -> ExecutionRequestSnapshotDto.ExtractorSnapshotDto.builder()
                        .variableName(extractor.getTargetVariableName())
                        .extractFrom(resolveExtractorSource(extractor.getExtractorType()))
                        .regex(extractor.getExpression())
                        .matchNo(1)
                        .defaultValue("")
                        .headerName(resolveExtractorHeaderName(extractor))
                        .build())
                .toList();
    }

    private List<ExecutionVariableSnapshotDto> buildVariableSnapshot(List<PerformanceScriptVariable> variables) {
        if (variables == null || variables.isEmpty()) {
            return List.of();
        }

        return variables.stream()
                .map(variable -> ExecutionVariableSnapshotDto.builder()
                        .name(variable.getKey())
                        .value(variable.getValue() == null ? "" : variable.getValue())
                        .source((variable.getScope() == null || variable.getScope().isBlank()) ? "imported" : variable.getScope())
                        .build())
                .toList();
    }

    private String resolveProtocol(PerformanceScript script, PerformanceScriptStep step) {
        if (step.getPath() != null && step.getPath().toLowerCase(Locale.ROOT).startsWith("https://")) {
            return "https";
        }
        if (step.getPath() != null && step.getPath().toLowerCase(Locale.ROOT).startsWith("http://")) {
            return "http";
        }
        if (script.getUrl() != null && script.getUrl().toLowerCase(Locale.ROOT).startsWith("https://")) {
            return "https";
        }
        return "http";
    }

    private Map<String, Object> parseJsonMap(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return Map.of();
        }

        try {
            return objectMapper.readValue(rawJson, new TypeReference<>() {});
        } catch (Exception ex) {
            log.warn("No se pudo parsear JSON de request snapshot: {}", ex.getMessage());
            return Map.of();
        }
    }

    private String toSnakeCase(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String resolveExtractorSource(String extractorType) {
        if (extractorType == null) {
            return "body";
        }
        String normalized = extractorType.toUpperCase(Locale.ROOT);
        if (normalized.contains("HEADER")) {
            return "header";
        }
        return "body";
    }

    private String resolveExtractorHeaderName(PerformanceScriptExtractor extractor) {
        if (extractor.getExtractorType() == null) {
            return "";
        }
        return extractor.getExtractorType().toUpperCase(Locale.ROOT).contains("HEADER")
                ? (extractor.getExpression() == null ? "" : extractor.getExpression())
                : "";
    }

    private Map<String, String> buildVariableValueMap(String stepId, List<PerformanceScriptVariable> variables) {
        if (variables == null || variables.isEmpty()) {
            return Map.of();
        }

        Map<String, String> globalVariables = new LinkedHashMap<>();
        Map<String, String> stepVariables = new LinkedHashMap<>();

        for (PerformanceScriptVariable variable : variables) {
            if (variable.getKey() == null || variable.getKey().isBlank() || variable.getValue() == null) {
                continue;
            }
            if (variable.getStepId() == null || variable.getStepId().isBlank()) {
                globalVariables.put(variable.getKey(), variable.getValue());
            } else if (variable.getStepId().equals(stepId)) {
                stepVariables.put(variable.getKey(), variable.getValue());
            }
        }

        Map<String, String> merged = new LinkedHashMap<>(globalVariables);
        merged.putAll(stepVariables);
        return merged;
    }

    private String resolvePreviewTemplate(String text, Map<String, String> variableValues) {
        if (text == null || text.isBlank() || variableValues == null || variableValues.isEmpty()) {
            return text;
        }

        String resolved = text;
        for (Map.Entry<String, String> entry : variableValues.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (key == null || key.isBlank() || value == null) {
                continue;
            }
            resolved = resolved.replace("${" + key + "}", value);
            resolved = resolved.replace("{{" + key + "}}", value);
        }
        return resolved;
    }

    private String resolveExecutionEnvironmentId(String requestEnvironmentId,
                                                 String scriptEnvironmentId,
                                                 String organizationId) {
        String normalizedRequestEnvironmentId = normalizeEnvironmentId(requestEnvironmentId);
        if (normalizedRequestEnvironmentId != null) {
            if (environmentRepository.existsActiveByIdAndOrganizationId(normalizedRequestEnvironmentId, organizationId)) {
                return normalizedRequestEnvironmentId;
            }
            log.warn("Se ignora environmentId del request por no existir/no pertenecer a la organizacion. environmentId={}, organizationId={}",
                    normalizedRequestEnvironmentId, organizationId);
        }

        String normalizedScriptEnvironmentId = normalizeEnvironmentId(scriptEnvironmentId);
        if (normalizedScriptEnvironmentId != null
                && environmentRepository.existsActiveByIdAndOrganizationId(normalizedScriptEnvironmentId, organizationId)) {
            return normalizedScriptEnvironmentId;
        }

        return null;
    }

    private String normalizeEnvironmentId(String environmentId) {
        if (environmentId == null) {
            return null;
        }

        String normalizedEnvironmentId = environmentId.trim();
        if (normalizedEnvironmentId.isBlank()) {
            return null;
        }

        // Algunos clientes envian "null" como texto literal.
        if ("null".equalsIgnoreCase(normalizedEnvironmentId)) {
            return null;
        }

        return normalizedEnvironmentId;
    }

    /**
     * Obtiene el progreso en tiempo real de una ejecución.
     *
     * @param executionId ID de la ejecución
     * @param organizationId ID de la organización actual
     * @return ExecutionProgressDto con estado y métricas en tiempo real
     */
    @Transactional(readOnly = true)
    public ExecutionProgressDto getExecutionProgress(String executionId, String organizationId) {
        PerformanceExecution execution = executionRepository.findActiveById(executionId)
                .orElseThrow(() -> new ExecutionNotFoundException(executionId));

        if (!execution.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(organizationId, executionId);
        }

        long totalRequests = execution.getTotalRequests() != null ? execution.getTotalRequests() : 0L;
        long totalErrors = execution.getTotalErrors() != null ? execution.getTotalErrors() : 0L;
        double errorRate = totalRequests > 0 ? (double) totalErrors / totalRequests * 100 : 0.0;

        return ExecutionProgressDto.builder()
                .executionId(executionId)
                .status(execution.getStatus())
                .totalRequests(totalRequests)
                .totalErrors(totalErrors)
                .avgResponseTimeMs(execution.getAvgResponseTimeMs())
                .errorRate(errorRate)
                .activeUsers(0L) // Provisto por el motor en implementaciones reales
                .message(buildProgressMessage(execution.getStatus()))
                .build();
    }

    /**
     * Cancela una ejecución en curso.
     * Solo se pueden cancelar ejecuciones en estado EN_COLA o EJECUTANDO.
     *
     * @param executionId ID de la ejecución a cancelar
     * @param organizationId ID de la organización actual
     * @param currentUserId ID del usuario que cancela
     * @return PerformanceExecutionDto con el estado actualizado
     */
    public PerformanceExecutionDto cancelExecution(String executionId,
                                                   String organizationId,
                                                   String currentUserId) {

        PerformanceExecution execution = executionRepository.findActiveById(executionId)
                .orElseThrow(() -> new ExecutionNotFoundException(executionId));

        if (!execution.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, executionId);
        }

        // Solo se puede cancelar si está EN_COLA o EJECUTANDO
        if (execution.getStatus() != ExecutionStatus.EN_COLA &&
                execution.getStatus() != ExecutionStatus.EJECUTANDO) {
            throw new ExecutionNotCancellableException(executionId, execution.getStatus().name());
        }

        // Señalizar al motor que detenga la ejecución
        performanceEngine.cancelExecution(executionId);

        // Actualizar estado a FALLIDA (no hay estado CANCELADA en el enum, se usa FALLIDA)
        execution.setStatus(ExecutionStatus.FALLIDA);
        execution.setExecutionEndedAt(LocalDateTime.now());
        PerformanceExecution updated = executionRepository.save(execution);

        log.info("Ejecución {} cancelada por usuario {}", executionId, currentUserId);

        return PerformanceExecutionDto.fromEntity(updated);
    }

    /**
     * Marca una ejecución completada como guardada con una etiqueta (RN-R10: no se guarda automáticamente).
     *
     * @param executionId ID de la ejecución a guardar
     * @param label etiqueta descriptiva para referencia futura
     * @param organizationId ID de la organización actual
     * @param currentUserId ID del usuario que guarda
     * @return PerformanceExecutionDto con is_saved=true
     */
    public PerformanceExecutionDto saveExecution(String executionId,
                                                 String label,
                                                 String organizationId,
                                                 String currentUserId) {

        PerformanceExecution execution = executionRepository.findActiveById(executionId)
                .orElseThrow(() -> new ExecutionNotFoundException(executionId));

        if (!execution.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, executionId);
        }

        execution.setIsSaved(true);
        if (label != null && !label.isBlank()) {
            execution.setLabel(label);
        }

        PerformanceExecution updated = executionRepository.save(execution);
        log.info("Ejecución {} guardada con etiqueta '{}'", executionId, label);

        return PerformanceExecutionDto.fromEntity(updated);
    }

    /**
     * Obtiene el panel completo de resultados de una ejecución terminada.
     *
     * @param executionId ID de la ejecución
     * @param organizationId ID de la organización actual
     * @return PerformanceExecutionDto con datos de ejecución
     */
    @Transactional(readOnly = true)
    public PerformanceExecutionDto getExecutionResults(String executionId, String organizationId) {
        PerformanceExecution execution = executionRepository.findActiveById(executionId)
                .orElseThrow(() -> new ExecutionNotFoundException(executionId));

        if (!execution.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(organizationId, executionId);
        }

        return PerformanceExecutionDto.fromEntity(execution);
    }

    /**
     * Obtiene el detalle de resultados por step de una ejecución.
     *
     * @param executionId ID de la ejecución
     * @param organizationId ID de la organización actual
     * @return List de PerformanceExecutionResultDto ordenados por stepOrder
     */
    @Transactional(readOnly = true)
    public List<PerformanceExecutionResultDto> getExecutionStepResults(String executionId, String organizationId) {
        PerformanceExecution execution = executionRepository.findActiveById(executionId)
                .orElseThrow(() -> new ExecutionNotFoundException(executionId));

        if (!execution.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(organizationId, executionId);
        }

        return resultRepository.findByExecutionIdOrderByStepOrder(executionId)
                .stream()
                .map(PerformanceExecutionResultDto::fromEntity)
                .toList();
    }

    /**
     * Lista las ejecuciones de un script con paginación.
     *
     * @param scriptId ID del script
     * @param organizationId ID de la organización actual
     * @param pageable paginación
     * @return Page de PerformanceExecutionDto ordenadas por fecha desc
     */
    @Transactional(readOnly = true)
    public Page<PerformanceExecutionDto> listExecutionsByScript(String scriptId,
                                                                String organizationId,
                                                                Pageable pageable) {
        // Validar que el script pertenece a la organización
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
                .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(organizationId, scriptId);
        }

        return executionRepository.findByScriptIdOrderByStartedAtDesc(scriptId, pageable)
                .map(PerformanceExecutionDto::fromEntity);
    }

        /**
         * Obtiene histórico de ejecuciones por script, incluyendo scripts hijos
         * (considerados como scripts de la misma colección).
         */
        @Transactional(readOnly = true)
        public ScriptExecutionHistoryDto getExecutionHistory(String scriptId, String organizationId) {
        PerformanceScript parentScript = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!parentScript.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(organizationId, scriptId);
        }

        Map<String, String> userNameCache = new LinkedHashMap<>();

        List<ScriptExecutionHistoryDto.ExecutionHistoryEntryDto> parentExecutions = executionRepository
            .findByScriptIdOrderByStartedAtDesc(parentScript.getId())
            .stream()
            .map(execution -> toExecutionHistoryEntry(execution, userNameCache))
            .toList();

        List<ScriptExecutionHistoryDto.ChildScriptExecutionHistoryDto> childScripts = scriptRepository
            .findByOrganizationIdAndCollectionId(organizationId, parentScript.getCollectionId())
            .stream()
            .filter(script -> !script.getId().equals(parentScript.getId()))
            .map(childScript -> ScriptExecutionHistoryDto.ChildScriptExecutionHistoryDto.builder()
                .scriptId(childScript.getId())
                .scriptName(childScript.getName())
                .executions(executionRepository.findByScriptIdOrderByStartedAtDesc(childScript.getId())
                    .stream()
                    .map(execution -> toExecutionHistoryEntry(execution, userNameCache))
                    .toList())
                .build())
            .toList();

        return ScriptExecutionHistoryDto.builder()
            .scriptId(parentScript.getId())
            .scriptName(parentScript.getName())
            .parentExecutions(parentExecutions)
            .childScripts(childScripts)
            .build();
        }

        // Punto 5: detalles de resultados de una ejecución
        @Transactional(readOnly = true)
        public List<ScriptExecutionHistoryDto.ExecutionResultDetailDto> getExecutionResultDetails(String executionId, String organizationId) {
            PerformanceExecution execution = executionRepository.findActiveById(executionId)
                .orElseThrow(() -> new ExecutionNotFoundException(executionId));

            if (!execution.getOrganizationId().equals(organizationId)) {
                throw new UnauthorizedScriptAccessException(organizationId, executionId);
            }

            return resultRepository.findByExecutionIdOrderByStepOrder(executionId)
                .stream()
                .map(r -> ScriptExecutionHistoryDto.ExecutionResultDetailDto.builder()
                    .executionId(r.getExecutionId())
                    .stepOrder(r.getStepOrder())
                    .requestUrl(r.getRequestUrl())
                    .statusCode(r.getResponseStatusCode())
                    .statusResponse(resolveStatusLabel(r.getResponseStatusCode()))
                    .responseTimeMs(r.getResponseTimeMs())
                    .errorMessage(r.getErrorMessage())
                    .responseBody(r.getResponseBody())
                    .build())
                .toList();
        }

        private String resolveStatusLabel(Integer statusCode) {
            if (statusCode == null) return "ERROR";
            if (statusCode >= 200 && statusCode < 300) return "OK";
            if (statusCode >= 400 && statusCode < 500) return "CLIENT_ERROR";
            if (statusCode >= 500) return "SERVER_ERROR";
            return "UNKNOWN";
        }

        @Transactional(readOnly = true)
        public SmokeTestReportDto getSmokeTestReport(String scriptId,
                             String executionId,
                             String organizationId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(organizationId, scriptId);
        }

        PerformanceExecution execution = executionRepository.findActiveById(executionId)
            .orElseThrow(() -> new ExecutionNotFoundException(executionId));

        if (!execution.getOrganizationId().equals(organizationId) || !execution.getScriptId().equals(scriptId)) {
            throw new UnauthorizedScriptAccessException(organizationId, executionId);
        }

        List<SmokeTestReportDto.SmokeTestRequestResultDto> requestResults = resultRepository
            .findByExecutionIdOrderByStepOrder(executionId)
            .stream()
            .map(result -> SmokeTestReportDto.SmokeTestRequestResultDto.builder()
                .stepId(result.getStepId())
                .order(result.getStepOrder())
                .method(result.getRequestMethod())
                .url(result.getRequestUrl())
                .responseStatusCode(result.getResponseStatusCode())
                .responseTimeMs(result.getResponseTimeMs())
                .success(result.getIsSuccess())
                .errorMessage(result.getErrorMessage())
                .build())
            .toList();

        return SmokeTestReportDto.builder()
            .scriptId(script.getId())
            .scriptName(script.getName())
            .executionId(execution.getId())
            .executionMode(execution.getExecutionMode())
            .status(execution.getStatus() != null ? execution.getStatus().name() : null)
            .startedAt(execution.getExecutionStartedAt())
            .endedAt(execution.getExecutionEndedAt())
            .totalRequests(execution.getTotalRequests())
            .totalErrors(execution.getTotalErrors())
            .requests(requestResults)
            .build();
        }

        private ScriptExecutionHistoryDto.ExecutionHistoryEntryDto toExecutionHistoryEntry(PerformanceExecution execution,
                                                                                            Map<String, String> userNameCache) {
        String createdByName = null;
        if (execution.getCreatedBy() != null && !execution.getCreatedBy().isBlank()) {
            createdByName = userNameCache.computeIfAbsent(execution.getCreatedBy(), userId ->
                userRepository.findById(userId)
                    .map(user -> user.getUsername() != null && !user.getUsername().isBlank() ? user.getUsername() : user.getEmail())
                    .orElse(userId)
            );
        }

        return ScriptExecutionHistoryDto.ExecutionHistoryEntryDto.builder()
            .executionId(execution.getId())
            .label(execution.getLabel())
            .executionMode(execution.getExecutionMode())
            .status(execution.getStatus() != null ? execution.getStatus().name() : null)
            .startedAt(execution.getExecutionStartedAt())
            .endedAt(execution.getExecutionEndedAt())
            .createdAt(execution.getCreatedAt())
            .createdByName(createdByName)
            .totalRequests(execution.getTotalRequests())
            .totalErrors(execution.getTotalErrors())
            .avgResponseTimeMs(execution.getAvgResponseTimeMs())
            .build();
        }

    /**
     * Compara dos ejecuciones y calcula los deltas de métricas.
     *
     * @param executionId ID de la ejecución actual
     * @param referenceExecutionId ID de la ejecución de referencia
     * @param organizationId ID de la organización actual
     * @return ExecutionComparisonDto con los deltas calculados
     */
    @Transactional(readOnly = true)
    public ExecutionComparisonDto compareExecutions(String executionId,
                                                    String referenceExecutionId,
                                                    String organizationId) {

        PerformanceExecution current = executionRepository.findActiveById(executionId)
                .orElseThrow(() -> new ExecutionNotFoundException(executionId));

        PerformanceExecution reference = executionRepository.findActiveById(referenceExecutionId)
                .orElseThrow(() -> new ExecutionNotFoundException(referenceExecutionId));

        // Validar que ambas pertenecen a la organización
        if (!current.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(organizationId, executionId);
        }
        if (!reference.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(organizationId, referenceExecutionId);
        }

        // Calcular deltas
        Long avgDelta = null;
        if (current.getAvgResponseTimeMs() != null && reference.getAvgResponseTimeMs() != null) {
            avgDelta = current.getAvgResponseTimeMs() - reference.getAvgResponseTimeMs();
        }

        Long reqDelta = null;
        if (current.getTotalRequests() != null && reference.getTotalRequests() != null) {
            reqDelta = current.getTotalRequests() - reference.getTotalRequests();
        }

        Long errDelta = null;
        if (current.getTotalErrors() != null && reference.getTotalErrors() != null) {
            errDelta = current.getTotalErrors() - reference.getTotalErrors();
        }

        Double errRateDelta = null;
        if (current.getTotalRequests() != null && reference.getTotalRequests() != null &&
                current.getTotalRequests() > 0 && reference.getTotalRequests() > 0) {
            double currentErrorRate = (double) (current.getTotalErrors() != null ? current.getTotalErrors() : 0)
                    / current.getTotalRequests() * 100;
            double referenceErrorRate = (double) (reference.getTotalErrors() != null ? reference.getTotalErrors() : 0)
                    / reference.getTotalRequests() * 100;
            errRateDelta = currentErrorRate - referenceErrorRate;
        }

        String summary = buildComparisonSummary(avgDelta, errRateDelta);

        return ExecutionComparisonDto.builder()
                .current(PerformanceExecutionDto.fromEntity(current))
                .reference(PerformanceExecutionDto.fromEntity(reference))
                .avgResponseTimeDelta(avgDelta)
                .totalRequestsDelta(reqDelta)
                .totalErrorsDelta(errDelta)
                .errorRateDelta(errRateDelta)
                .comparisonSummary(summary)
                .build();
    }

    /**
     * Ejecuta los scripts de una colección. Puede iniciarlos en paralelo para reducir el tiempo de arranque.
     */
    public CollectionExecutionResultDto initiateCollectionExecution(String collectionId,
                                                                    InitiateCollectionExecutionDto dto,
                                                                    String organizationId,
                                                                    String currentUserId) {
        List<PerformanceScript> scripts = scriptRepository.findByOrganizationIdAndCollectionId(organizationId, collectionId);
        if (scripts.isEmpty()) {
            throw new ScriptNotFoundException(collectionId);
        }

        List<PerformanceScript> selected = scripts;
        if (dto != null && dto.getScriptIds() != null && !dto.getScriptIds().isEmpty()) {
            selected = scripts.stream()
                .filter(script -> dto.getScriptIds().contains(script.getId()))
                .toList();
        }

        boolean parallel = dto != null && Boolean.TRUE.equals(dto.getParallel());
        List<PerformanceExecutionDto> started = new ArrayList<>();
        Map<String, String> failures = new LinkedHashMap<>();

        if (parallel) {
            List<CompletableFuture<Void>> futures = selected.stream().map(script ->
                CompletableFuture.runAsync(() -> startSingleScriptExecution(script, dto, organizationId, currentUserId, started, failures))
            ).toList();
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        } else {
            for (PerformanceScript script : selected) {
                startSingleScriptExecution(script, dto, organizationId, currentUserId, started, failures);
            }
        }

        return CollectionExecutionResultDto.builder()
            .totalRequested(selected.size())
            .totalStarted(started.size())
            .executions(started)
            .failures(failures)
            .build();
    }

    private void startSingleScriptExecution(PerformanceScript script,
                                            InitiateCollectionExecutionDto dto,
                                            String organizationId,
                                            String currentUserId,
                                            List<PerformanceExecutionDto> started,
                                            Map<String, String> failures) {
        try {
            InitiateExecutionDto request = InitiateExecutionDto.builder()
                .scriptId(script.getId())
                .executionMode(dto != null ? dto.getExecutionMode() : null)
                .environmentId(dto != null ? dto.getEnvironmentId() : null)
                .label(buildLabel(script, dto))
                .build();
            PerformanceExecutionDto execution = initiateExecution(request, organizationId, currentUserId);
            synchronized (started) {
                started.add(execution);
            }
        } catch (Exception e) {
            synchronized (failures) {
                failures.put(script.getId(), e.getMessage());
            }
        }
    }

    private String buildLabel(PerformanceScript script, InitiateCollectionExecutionDto dto) {
        if (dto == null || dto.getLabelPrefix() == null || dto.getLabelPrefix().isBlank()) {
            return script.getName();
        }
        return dto.getLabelPrefix() + " - " + script.getName();
    }

    // ---- Helpers privados ----

    private String buildProgressMessage(ExecutionStatus status) {
        return switch (status) {
            case EN_COLA -> "Ejecución en cola, esperando motor disponible";
            case EJECUTANDO -> "Ejecución en progreso";
            case COMPLETADA -> "Ejecución completada correctamente";
            case FALLIDA -> "Ejecución terminada con errores o cancelada";
        };
    }

    private boolean isTerminalStatus(ExecutionStatus status) {
        return status == ExecutionStatus.COMPLETADA || status == ExecutionStatus.FALLIDA;
    }

    private Integer resolveScriptExecutionStatusCode(List<PerformanceExecutionResultDto> results,
                                                     ExecutionStatus executionStatus) {
        if (results != null && !results.isEmpty()) {
            PerformanceExecutionResultDto firstFailed = results.stream()
                .filter(result -> Boolean.FALSE.equals(result.getIsSuccess()))
                .findFirst()
                .orElse(null);
            if (firstFailed != null) {
                return sanitizeHttpStatusCode(firstFailed.getResponseStatusCode(), 500);
            }

            Integer firstStatusCode = results.stream()
                .map(PerformanceExecutionResultDto::getResponseStatusCode)
                .filter(code -> code != null && code >= 100 && code <= 599)
                .findFirst()
                .orElse(null);
            if (firstStatusCode != null) {
                return firstStatusCode;
            }
        }

        return executionStatus == ExecutionStatus.COMPLETADA ? 200 : 500;
    }

    private Integer sanitizeHttpStatusCode(Integer statusCode, int fallback) {
        if (statusCode == null || statusCode < 100 || statusCode > 599) {
            return fallback;
        }
        return statusCode;
    }

    private void waitForNextPoll() {
        try {
            Thread.sleep(250L);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("La espera de resultado fue interrumpida", interruptedException);
        }
    }

    private String buildComparisonSummary(Long avgDelta, Double errRateDelta) {
        if (avgDelta == null && errRateDelta == null) {
            return "Sin datos suficientes para comparar";
        }
        StringBuilder sb = new StringBuilder();
        if (avgDelta != null) {
            if (avgDelta > 0) {
                sb.append("Tiempo promedio aumentó ").append(avgDelta).append("ms. ");
            } else if (avgDelta < 0) {
                sb.append("Tiempo promedio mejoró ").append(Math.abs(avgDelta)).append("ms. ");
            } else {
                sb.append("Tiempo promedio sin cambios. ");
            }
        }
        if (errRateDelta != null) {
            if (errRateDelta > 0) {
                sb.append(String.format("Tasa de error aumentó %.2f%%. ", errRateDelta));
            } else if (errRateDelta < 0) {
                sb.append(String.format("Tasa de error mejoró %.2f%%. ", Math.abs(errRateDelta)));
            } else {
                sb.append("Tasa de error sin cambios.");
            }
        }
        return sb.toString().trim();
    }
}
