package com.performance.scriptsPerformance.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.performance.scriptsPerformance.dto.PerformanceParentScriptViewDto;
import com.performance.scriptsPerformance.dto.PerformanceParentScriptModelDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptAssertionDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptExtractorDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptStepDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptSummaryDto;
import com.performance.scriptsPerformance.dto.ScriptVariableDto;
import com.performance.scriptsPerformance.entity.PerformanceSavedScript;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.entity.PerformanceScriptAssertion;
import com.performance.scriptsPerformance.entity.PerformanceScriptExtractor;
import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import com.performance.scriptsPerformance.entity.PerformanceScriptVariable;
import com.performance.scriptsPerformance.exception.ScriptNotFoundException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceScriptAssertionRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptExtractorRepository;
import com.performance.scriptsPerformance.repository.PerformanceSavedScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptVariableRepository;
import com.kraken.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class PerformanceSavedScriptService {

    private final PerformanceSavedScriptRepository savedScriptRepository;
    private final PerformanceScriptRepository scriptRepository;
    private final PerformanceScriptStepRepository stepRepository;
    private final UserRepository userRepository;
    private final PerformanceScriptAssertionRepository assertionRepository;
    private final PerformanceScriptExtractorRepository extractorRepository;
    private final PerformanceScriptVariableRepository variableRepository;
    private final PerformanceScriptService scriptService;
    private final ObjectMapper objectMapper;

    public PerformanceParentScriptViewDto saveScript(String scriptId,
                                                     PerformanceParentScriptViewDto request,
                                                     String organizationId,
                                                     String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!organizationId.equals(script.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        PerformanceSavedScript saved = savedScriptRepository.findTopByScriptIdAndOrganizationIdOrderByCreatedAtDesc(scriptId, organizationId);
        LocalDateTime now = LocalDateTime.now();
        if (saved == null) {
            saved = PerformanceSavedScript.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(scriptId)
                .organizationId(organizationId)
                .isFinalized(false)
                .notes(null)
                .createdBy(currentUserId)
                .variablesJson("{}")
                .build();
        }

        PerformanceParentScriptViewDto snapshot = normalizeSnapshot(
            request != null ? request : scriptService.getParentScriptView(scriptId, organizationId),
            script,
            currentUserId,
            saved.getCreatedAt(),
            now);

        // Persiste también la configuración del árbol (steps/assertions/extractors/variables)
        // para que el guardado principal no deje datos únicamente en snapshot JSON.
        syncSnapshotRequests(script, snapshot, currentUserId);

        saved = savedScriptRepository.save(saved);
        snapshot.setCreatedAt(saved.getCreatedAt());
        snapshot.setUpdatedAt(saved.getUpdatedAt() != null ? saved.getUpdatedAt() : saved.getCreatedAt());
        saved.setVariablesJson(writeSnapshot(snapshot, scriptId));
        savedScriptRepository.save(saved);
        return snapshot;
    }

    @Transactional(readOnly = true)
    public Page<PerformanceParentScriptViewDto> listSavedScripts(String organizationId, Pageable pageable) {
        return savedScriptRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId, pageable)
            .map(this::readSnapshot);
    }

    @Transactional(readOnly = true)
    public Page<PerformanceScriptSummaryDto> listSavedScriptSummaries(String organizationId,
                                                                      String currentUserId,
                                                                      String username,
                                                                      String organizationName,
                                                                      String name,
                                                                      String scriptType,
                                                                      Pageable pageable) {
        String normalizedName = normalizeFilter(name);
        String normalizedScriptType = normalizeFilter(scriptType);

        Page<PerformanceSavedScript> savedPage = savedScriptRepository.findByOrganizationIdWithFilters(
            organizationId,
            normalizedName,
            normalizedScriptType,
            pageable
        );

        if (savedPage.hasContent()) {
            return savedPage.map(saved -> {
                PerformanceParentScriptViewDto snapshot = readSnapshot(saved);
                int totalSteps = snapshot.getScriptModel() != null && snapshot.getScriptModel().getRequests() != null
                    ? snapshot.getScriptModel().getRequests().size()
                    : 0;

                return PerformanceScriptSummaryDto.builder()
                    .scriptId(snapshot.getId())
                    .name(snapshot.getName())
                    .description(snapshot.getDescription())
                    .organizationName(organizationName)
                    .userId(currentUserId)
                    .username(username)
                    .scriptType(snapshot.getScriptType())
                    .totalSteps(totalSteps)
                    .build();
            });
        }

        return scriptService.listScriptSummaries(
            organizationId,
            currentUserId,
            username,
            organizationName,
            normalizedName,
            normalizedScriptType,
            pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<PerformanceParentScriptViewDto> listSavedSnapshotsWithFilters(String organizationId,
                                                                               String name,
                                                                               String scriptType,
                                                                               Pageable pageable) {
        String normalizedName = normalizeFilter(name);
        String normalizedScriptType = normalizeFilter(scriptType);
        return scriptRepository.findActiveScriptsByOrganizationIdWithFilters(
            organizationId,
            normalizedName,
            normalizedScriptType,
            pageable
        ).map(script -> convertScriptToSnapshot(script, organizationId));
    }

    private PerformanceParentScriptViewDto convertScriptToSnapshot(PerformanceScript script, String organizationId) {
        // Siempre carga datos frescos de performance_script y tablas relacionadas
        PerformanceParentScriptViewDto snapshot = scriptService.getParentScriptView(script.getId(), organizationId);

        // Si existe un snapshot guardado, superpone solo los metadatos personalizados
        // (userId, clientId, clientName, timestamps) sobre los datos frescos del DB
        PerformanceSavedScript saved = savedScriptRepository.findTopByScriptIdAndOrganizationIdOrderByCreatedAtDesc(
            script.getId(),
            organizationId
        );

        if (saved != null) {
            PerformanceParentScriptViewDto savedMeta = readSnapshot(saved);
            if (savedMeta.getClientId() != null) {
                snapshot.setClientId(savedMeta.getClientId());
            }
            if (savedMeta.getClientName() != null) {
                snapshot.setClientName(savedMeta.getClientName());
            }
            if (savedMeta.getUserId() != null) {
                snapshot.setUserId(savedMeta.getUserId());
            }
            snapshot.setCreatedAt(saved.getCreatedAt());
            snapshot.setUpdatedAt(saved.getUpdatedAt() != null ? saved.getUpdatedAt() : saved.getCreatedAt());
        }

        // Popula username desde userId
        if (snapshot.getUserId() != null) {
            userRepository.findById(snapshot.getUserId())
                .ifPresent(user -> snapshot.setUsername(user.getUsername()));
        }

        return snapshot;
    }

    private String normalizeFilter(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    @Transactional(readOnly = true)
    public PerformanceParentScriptViewDto getSavedScript(String savedScriptId, String organizationId) {
        PerformanceSavedScript saved = getSavedScriptEntity(savedScriptId, organizationId, savedScriptId);
        return readSnapshot(saved);
    }

    public PerformanceParentScriptViewDto updateSavedScript(String savedScriptId,
                                                            PerformanceParentScriptViewDto request,
                                                            String organizationId,
                                                            String currentUserId) {
        PerformanceSavedScript saved = getOrCreateSavedScriptEntity(savedScriptId, organizationId, currentUserId);
        String scriptId = saved.getScriptId();
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        PerformanceParentScriptViewDto currentSnapshot = readSnapshot(saved);
        PerformanceParentScriptViewDto mergedSnapshot = mergeIncomingSnapshot(currentSnapshot, request);

        PerformanceParentScriptViewDto snapshot = normalizeSnapshot(
            mergedSnapshot,
            script,
            currentUserId,
            saved.getCreatedAt(),
            LocalDateTime.now());

        syncSnapshotRequests(script, snapshot, currentUserId);
        
        saved.setVariablesJson(writeSnapshot(snapshot, saved.getScriptId()));
        saved = savedScriptRepository.save(saved);
        snapshot.setCreatedAt(saved.getCreatedAt());
        snapshot.setUpdatedAt(saved.getUpdatedAt() != null ? saved.getUpdatedAt() : snapshot.getUpdatedAt());
        return snapshot;
    }

    private PerformanceSavedScript getOrCreateSavedScriptEntity(String savedScriptId,
                                                                String organizationId,
                                                                String actorId) {
        PerformanceSavedScript saved = savedScriptRepository.findById(savedScriptId)
            .orElseGet(() -> savedScriptRepository.findTopByScriptIdAndOrganizationIdOrderByCreatedAtDesc(savedScriptId, organizationId));

        if (saved != null) {
            if (!organizationId.equals(saved.getOrganizationId())) {
                throw new UnauthorizedScriptAccessException(actorId, savedScriptId);
            }
            return saved;
        }

        PerformanceScript script = scriptRepository.findActiveById(savedScriptId)
            .orElseThrow(() -> new ScriptNotFoundException("Saved script not found: " + savedScriptId));

        if (!organizationId.equals(script.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(actorId, savedScriptId);
        }

        PerformanceParentScriptViewDto baseSnapshot = normalizeSnapshot(
            scriptService.getParentScriptView(script.getId(), organizationId),
            script,
            actorId,
            null,
            LocalDateTime.now());

        PerformanceSavedScript created = PerformanceSavedScript.builder()
            .id(UUID.randomUUID().toString())
            .scriptId(script.getId())
            .organizationId(organizationId)
            .isFinalized(false)
            .notes(null)
            .createdBy(actorId)
            .variablesJson(writeSnapshot(baseSnapshot, script.getId()))
            .build();

        return savedScriptRepository.save(created);
    }

    private PerformanceSavedScript getSavedScriptEntity(String savedScriptId, String organizationId, String actorId) {
        PerformanceSavedScript saved = savedScriptRepository.findById(savedScriptId)
            .orElseGet(() -> savedScriptRepository.findTopByScriptIdAndOrganizationIdOrderByCreatedAtDesc(savedScriptId, organizationId));

        if (saved == null) {
            throw new ScriptNotFoundException("Saved script not found: " + savedScriptId);
        }

        if (!organizationId.equals(saved.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(actorId, savedScriptId);
        }

        return saved;
    }

    private PerformanceParentScriptViewDto readSnapshot(PerformanceSavedScript saved) {
        try {
            PerformanceParentScriptViewDto snapshot = objectMapper.readValue(saved.getVariablesJson(), PerformanceParentScriptViewDto.class);
            if (snapshot.getCreatedAt() == null) {
                snapshot.setCreatedAt(saved.getCreatedAt());
            }
            if (snapshot.getUpdatedAt() == null) {
                snapshot.setUpdatedAt(saved.getUpdatedAt() != null ? saved.getUpdatedAt() : saved.getCreatedAt());
            }
            return snapshot;
        } catch (JsonProcessingException e) {
            log.error("Error deserializando snapshot de guardado para script guardado {}: {}", saved.getId(), e.getMessage(), e);
            PerformanceScript script = scriptRepository.findActiveById(saved.getScriptId())
                .orElseThrow(() -> new ScriptNotFoundException(saved.getScriptId()));
            return normalizeSnapshot(
                scriptService.getParentScriptView(saved.getScriptId(), saved.getOrganizationId()),
                script,
                saved.getCreatedBy(),
                saved.getCreatedAt(),
                saved.getUpdatedAt() != null ? saved.getUpdatedAt() : saved.getCreatedAt());
        }
    }

    private String writeSnapshot(PerformanceParentScriptViewDto snapshot, String scriptId) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            log.error("Error serializando snapshot de guardado para script {}: {}", scriptId, e.getMessage(), e);
            throw new IllegalStateException("No se pudo serializar el script guardado", e);
        }
    }

    private PerformanceParentScriptViewDto normalizeSnapshot(PerformanceParentScriptViewDto source,
                                                             PerformanceScript script,
                                                             String currentUserId,
                                                             LocalDateTime createdAt,
                                                             LocalDateTime updatedAt) {
        PerformanceParentScriptViewDto snapshot = source != null ? source : new PerformanceParentScriptViewDto();
        snapshot.setId(snapshot.getId() != null ? snapshot.getId() : script.getId());
        snapshot.setName(snapshot.getName() != null ? snapshot.getName() : script.getName());
        snapshot.setDescription(snapshot.getDescription() != null ? snapshot.getDescription() : script.getDescription());
        snapshot.setClientId(snapshot.getClientId());
        snapshot.setClientName(snapshot.getClientName());
        snapshot.setUserId(snapshot.getUserId() != null ? snapshot.getUserId() : currentUserId);

        String incomingScriptType = snapshot.getScriptType();
        if (incomingScriptType == null || incomingScriptType.isBlank()) {
            snapshot.setScriptType(script.getScriptType());
        }

        String incomingOrigin = snapshot.getOrigin();
        if (incomingOrigin == null || incomingOrigin.isBlank()) {
            snapshot.setOrigin("manual");
        }

        snapshot.setCreatedAt(createdAt);
        snapshot.setUpdatedAt(updatedAt);
        return snapshot;
    }

    private PerformanceParentScriptViewDto mergeIncomingSnapshot(PerformanceParentScriptViewDto current,
                                                                  PerformanceParentScriptViewDto incoming) {
        if (incoming == null) {
            return current != null ? cloneSnapshot(current) : new PerformanceParentScriptViewDto();
        }

        PerformanceParentScriptViewDto merged = current != null ? cloneSnapshot(current) : new PerformanceParentScriptViewDto();

        if (incoming.getId() != null) {
            merged.setId(incoming.getId());
        }
        if (incoming.getName() != null) {
            merged.setName(incoming.getName());
        }
        if (incoming.getDescription() != null) {
            merged.setDescription(incoming.getDescription());
        }
        if (incoming.getClientId() != null) {
            merged.setClientId(incoming.getClientId());
        }
        if (incoming.getClientName() != null) {
            merged.setClientName(incoming.getClientName());
        }
        if (incoming.getUserId() != null) {
            merged.setUserId(incoming.getUserId());
        }
        if (incoming.getScriptType() != null) {
            merged.setScriptType(incoming.getScriptType());
        }
        if (incoming.getOrigin() != null) {
            merged.setOrigin(incoming.getOrigin());
        }

        if (incoming.getScriptModel() == null) {
            return merged;
        }

        PerformanceParentScriptModelDto mergedModel = merged.getScriptModel() != null
            ? cloneScriptModel(merged.getScriptModel())
            : new PerformanceParentScriptModelDto();
        PerformanceParentScriptModelDto incomingModel = incoming.getScriptModel();

        if (incomingModel.getProtocol() != null) {
            mergedModel.setProtocol(incomingModel.getProtocol());
        }
        if (incomingModel.getVariables() != null) {
            mergedModel.setVariables(cloneVariables(incomingModel.getVariables()));
        }
        if (incomingModel.getDataFiles() != null) {
            mergedModel.setDataFiles(new ArrayList<>(incomingModel.getDataFiles()));
        }

        if (incomingModel.getRequests() != null) {
            // La lista de requests enviada por el cliente es fuente de verdad.
            // Evita que steps previamente eliminados reaparezcan al guardar.
            List<PerformanceScriptStepDto> incomingRequests = incomingModel.getRequests().stream()
                .filter(Objects::nonNull)
                .map(this::cloneStep)
                .collect(Collectors.toCollection(ArrayList::new));
            incomingRequests.sort(Comparator.comparingInt(step -> step.getStepOrder() != null ? step.getStepOrder() : Integer.MAX_VALUE));
            mergedModel.setRequests(incomingRequests);
        }

        merged.setScriptModel(mergedModel);
        return merged;
    }

    private int findRequestIndex(List<PerformanceScriptStepDto> requests, PerformanceScriptStepDto incomingStep) {
        for (int i = 0; i < requests.size(); i++) {
            PerformanceScriptStepDto current = requests.get(i);
            if (current == null) {
                continue;
            }
            if (incomingStep.getId() != null && !incomingStep.getId().isBlank() && incomingStep.getId().equals(current.getId())) {
                return i;
            }
            if ((incomingStep.getId() == null || incomingStep.getId().isBlank())
                && incomingStep.getStepOrder() != null
                && incomingStep.getStepOrder().equals(current.getStepOrder())) {
                return i;
            }
        }
        return -1;
    }

    private PerformanceScriptStepDto mergeStep(PerformanceScriptStepDto current, PerformanceScriptStepDto incoming) {
        PerformanceScriptStepDto merged = current != null ? cloneStep(current) : new PerformanceScriptStepDto();

        if (incoming.getId() != null) {
            merged.setId(incoming.getId());
        }
        if (incoming.getStepOrder() != null) {
            merged.setStepOrder(incoming.getStepOrder());
        }
        if (incoming.getName() != null) {
            merged.setName(incoming.getName());
        }
        if (incoming.getDescription() != null) {
            merged.setDescription(incoming.getDescription());
        }
        if (incoming.getProtocol() != null) {
            merged.setProtocol(incoming.getProtocol());
        }
        if (incoming.getMethod() != null) {
            merged.setMethod(incoming.getMethod());
        }
        if (incoming.getUrl() != null) {
            merged.setUrl(incoming.getUrl());
        }
        if (incoming.getPath() != null) {
            merged.setPath(incoming.getPath());
        }
        if (incoming.getHeaders() != null) {
            merged.setHeaders(incoming.getHeaders());
        }
        if (incoming.getParams() != null) {
            merged.setParams(incoming.getParams());
        }
        if (incoming.getQueryParams() != null) {
            merged.setQueryParams(incoming.getQueryParams());
        }
        if (incoming.getBodyType() != null) {
            merged.setBodyType(incoming.getBodyType());
        }
        if (incoming.getBody() != null) {
            merged.setBody(incoming.getBody());
        }
        if (incoming.getThinkTimeMs() != null) {
            merged.setThinkTimeMs(incoming.getThinkTimeMs());
        }
        if (incoming.getEnabled() != null) {
            merged.setEnabled(incoming.getEnabled());
        }
        if (incoming.getPreScript() != null) {
            merged.setPreScript(incoming.getPreScript());
        }
        if (incoming.getPostScript() != null) {
            merged.setPostScript(incoming.getPostScript());
        }
        if (incoming.getAssertions() != null) {
            merged.setAssertions(cloneAssertions(incoming.getAssertions()));
        }
        if (incoming.getExtractors() != null) {
            merged.setExtractors(cloneExtractors(incoming.getExtractors()));
        }
        if (incoming.getVariables() != null) {
            merged.setVariables(cloneVariables(incoming.getVariables()));
        }
        if (incoming.getStepAuth() != null) {
            merged.setStepAuth(incoming.getStepAuth());
        }

        return merged;
    }

    private PerformanceParentScriptViewDto cloneSnapshot(PerformanceParentScriptViewDto source) {
        return objectMapper.convertValue(source, PerformanceParentScriptViewDto.class);
    }

    private PerformanceParentScriptModelDto cloneScriptModel(PerformanceParentScriptModelDto source) {
        return objectMapper.convertValue(source, PerformanceParentScriptModelDto.class);
    }

    private PerformanceScriptStepDto cloneStep(PerformanceScriptStepDto source) {
        return objectMapper.convertValue(source, PerformanceScriptStepDto.class);
    }

    private List<PerformanceScriptStepDto> cloneRequests(List<PerformanceScriptStepDto> source) {
        return source.stream()
            .map(this::cloneStep)
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private List<PerformanceScriptAssertionDto> cloneAssertions(List<PerformanceScriptAssertionDto> source) {
        return source.stream()
            .map(item -> objectMapper.convertValue(item, PerformanceScriptAssertionDto.class))
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private List<PerformanceScriptExtractorDto> cloneExtractors(List<PerformanceScriptExtractorDto> source) {
        return source.stream()
            .map(item -> objectMapper.convertValue(item, PerformanceScriptExtractorDto.class))
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private List<ScriptVariableDto> cloneVariables(List<ScriptVariableDto> source) {
        return source.stream()
            .map(item -> objectMapper.convertValue(item, ScriptVariableDto.class))
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private void syncSnapshotRequests(PerformanceScript script,
                                      PerformanceParentScriptViewDto snapshot,
                                      String currentUserId) {
        if (snapshot == null || snapshot.getScriptModel() == null || snapshot.getScriptModel().getRequests() == null) {
            return;
        }

        List<PerformanceScriptStep> existingSteps = stepRepository.findByScriptIdOrderByStepOrder(script.getId());
        Map<String, PerformanceScriptStep> existingById = new HashMap<>();
        for (PerformanceScriptStep existingStep : existingSteps) {
            existingById.put(existingStep.getId(), existingStep);
        }

        int fallbackOrder = 1;
        Set<String> processedStepIds = new HashSet<>();
        for (PerformanceScriptStepDto requestStep : snapshot.getScriptModel().getRequests()) {
            if (requestStep == null) {
                continue;
            }

            int resolvedOrder = requestStep.getStepOrder() != null ? requestStep.getStepOrder() : fallbackOrder;
            String resolvedPath = resolvePath(script, requestStep);

            PerformanceScriptStep step = resolveStepForUpsert(
                script,
                requestStep,
                existingSteps,
                existingById,
                processedStepIds,
                resolvedOrder,
                resolvedPath,
                currentUserId);

            step.setStepOrder(resolvedOrder);
            step.setName(requestStep.getName() != null ? requestStep.getName() : "step-" + resolvedOrder);
            step.setDescription(requestStep.getDescription());
            step.setMethod(requestStep.getMethod() != null ? requestStep.getMethod().trim().toUpperCase() : "GET");
            step.setPath(resolvedPath);
            step.setHeadersJson(normalizeTemplateSyntax(writeJsonNode(requestStep.getHeaders())));
            step.setQueryParamsJson(normalizeTemplateSyntax(writeJsonNode(requestStep.getQueryParams() != null ? requestStep.getQueryParams() : requestStep.getParams())));
            step.setBodyType(requestStep.getBodyType());
            step.setBody(normalizeTemplateSyntax(requestStep.getBody()));
            step.setEnabled(requestStep.getEnabled() == null ? Boolean.TRUE : requestStep.getEnabled());
            step.setPreScript(requestStep.getPreScript());
            step.setPostScript(requestStep.getPostScript());
            step.setUpdatedBy(currentUserId);
            stepRepository.save(step);
            processedStepIds.add(step.getId());

            syncStepAssertions(script, step, requestStep, currentUserId);
            syncStepExtractors(script, step, requestStep, currentUserId);
            syncStepVariables(script, step, requestStep, currentUserId);

            requestStep.setId(step.getId());
            requestStep.setStepOrder(step.getStepOrder());
            requestStep.setPath(resolvedPath);
            requestStep.setUrl(resolvedPath);
            fallbackOrder++;
        }

        // Soft-delete de pasos removidos del payload para evitar que reaparezcan al recargar.
        LocalDateTime now = LocalDateTime.now();
        for (PerformanceScriptStep existingStep : existingSteps) {
            if (processedStepIds.contains(existingStep.getId())) {
                continue;
            }

            existingStep.setDeletedAt(now);
            existingStep.setUpdatedBy(currentUserId);
            stepRepository.save(existingStep);

            for (PerformanceScriptAssertion assertion : assertionRepository.findBySourceStepId(existingStep.getId())) {
                assertion.setDeletedAt(now);
                assertionRepository.save(assertion);
            }

            for (PerformanceScriptExtractor extractor : extractorRepository.findBySourceStepId(existingStep.getId())) {
                extractor.setDeletedAt(now);
                extractorRepository.save(extractor);
            }

            variableRepository.deleteAll(variableRepository.findByScriptIdAndStepIdAndOrganizationIdOrderByCreatedAtAsc(
                script.getId(), existingStep.getId(), script.getOrganizationId()));
        }
    }

    private PerformanceScriptStep resolveStepForUpsert(PerformanceScript script,
                                                       PerformanceScriptStepDto requestStep,
                                                       List<PerformanceScriptStep> existingSteps,
                                                       Map<String, PerformanceScriptStep> existingById,
                                                       Set<String> processedStepIds,
                                                       int resolvedOrder,
                                                       String resolvedPath,
                                                       String currentUserId) {
        String incomingId = requestStep.getId();
        if (incomingId != null && !incomingId.isBlank() && !"0".equals(incomingId.trim())) {
            PerformanceScriptStep byId = existingById.get(incomingId);
            if (byId != null) {
                return byId;
            }
        }

        for (PerformanceScriptStep existingStep : existingSteps) {
            if (processedStepIds.contains(existingStep.getId())) {
                continue;
            }
            if (existingStep.getStepOrder() != null && existingStep.getStepOrder() == resolvedOrder) {
                return existingStep;
            }
        }

        String incomingMethod = requestStep.getMethod() != null ? requestStep.getMethod().trim().toUpperCase() : "GET";
        String incomingName = requestStep.getName() != null ? requestStep.getName().trim() : "";
        for (PerformanceScriptStep existingStep : existingSteps) {
            if (processedStepIds.contains(existingStep.getId())) {
                continue;
            }

            String existingMethod = existingStep.getMethod() != null ? existingStep.getMethod().trim().toUpperCase() : "GET";
            String existingName = existingStep.getName() != null ? existingStep.getName().trim() : "";
            String existingPath = existingStep.getPath() != null ? existingStep.getPath().trim() : "";

            if (incomingMethod.equals(existingMethod)
                && incomingName.equals(existingName)
                && resolvedPath.equals(existingPath)) {
                return existingStep;
            }
        }

        return PerformanceScriptStep.builder()
            .id(UUID.randomUUID().toString())
            .scriptId(script.getId())
            .organizationId(script.getOrganizationId())
            .createdBy(currentUserId)
            .build();
    }

    private void syncStepAssertions(PerformanceScript script,
                                    PerformanceScriptStep step,
                                    PerformanceScriptStepDto requestStep,
                                    String currentUserId) {
        List<PerformanceScriptAssertionDto> incoming = requestStep.getAssertions();
        if (incoming == null) {
            return;
        }

        // Reemplazo total por step para evitar duplicados entre guardados sucesivos.
        LocalDateTime now = LocalDateTime.now();
        for (PerformanceScriptAssertion existing : assertionRepository.findBySourceStepId(step.getId())) {
            existing.setDeletedAt(now);
            assertionRepository.save(existing);
        }

        Set<String> assertionKeys = new HashSet<>();

        for (PerformanceScriptAssertionDto dto : incoming) {
            if (dto == null) {
                continue;
            }

            String assertionType = normalizeAssertionType(firstNonBlank(dto.getAssertionType(), dto.getField()));
            if (assertionType == null || assertionType.isBlank()) {
                assertionType = "TEXT_RESPONSE";
            }
            String expression = normalizeAssertionExpression(firstNonBlank(dto.getExpression(), dto.getField()), assertionType);
            if (expression == null) {
                expression = "";
            }
            String expected = Objects.toString(firstNonBlank(dto.getExpectedValue(), dto.getValue()), "");
            String comparator = normalizeAssertionComparator(firstNonBlank(dto.getComparator(), dto.getOperator()));
            String dedupeKey = assertionType + "::" + expression + "::" + expected + "::" + Objects.toString(comparator, "");
            if (!assertionKeys.add(dedupeKey)) {
                continue;
            }

            // CREATE new assertion with auto-generated UUID
            PerformanceScriptAssertion assertion = PerformanceScriptAssertion.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(script.getId())
                .organizationId(script.getOrganizationId())
                .build();

            assertion.setStepId(step.getId());
            assertion.setSourceStepId(step.getId());
            assertion.setName(dto.getName() != null && !dto.getName().isBlank() ? dto.getName() : "assertion-" + step.getStepOrder());
            assertion.setDescription(dto.getDescription());
            assertion.setAssertionType(assertionType);
            assertion.setExpression(expression);
            assertion.setExpectedValue(firstNonBlank(dto.getExpectedValue(), dto.getValue()));
            assertion.setComparator(comparator);

            assertion = assertionRepository.save(assertion);
            log.debug("Saved assertion [{}] with fresh UUID for step [{}]", assertion.getId(), step.getId());
        }

        List<PerformanceScriptAssertionDto> responseItems = assertionRepository.findBySourceStepId(step.getId())
            .stream()
            .map(PerformanceScriptAssertionDto::fromEntity)
            .toList();
        requestStep.setAssertions(responseItems);
    }

    private void syncStepExtractors(PerformanceScript script,
                                    PerformanceScriptStep step,
                                    PerformanceScriptStepDto requestStep,
                                    String currentUserId) {
        List<PerformanceScriptExtractorDto> incoming = requestStep.getExtractors();
        if (incoming == null) {
            return;
        }

        // Reemplazo total por step para evitar duplicados entre guardados sucesivos.
        LocalDateTime now = LocalDateTime.now();
        for (PerformanceScriptExtractor existing : extractorRepository.findBySourceStepId(step.getId())) {
            existing.setDeletedAt(now);
            extractorRepository.save(existing);
        }

        Set<String> extractorKeys = new HashSet<>();

        for (PerformanceScriptExtractorDto dto : incoming) {
            if (dto == null) {
                continue;
            }

            String extractorType = dto.getExtractorType() != null && !dto.getExtractorType().isBlank() ? dto.getExtractorType() : "BODY_JSONPATH";
            String expression = dto.getExpression() != null ? dto.getExpression() : "";
            String targetVariable = firstNonBlank(dto.getVariableName(), dto.getTargetVariableName());
            if (targetVariable == null || targetVariable.isBlank()) {
                targetVariable = dto.getName();
            }
            if (targetVariable == null || targetVariable.isBlank()) {
                targetVariable = "var_" + step.getStepOrder();
            }
            String scope = normalizeExtractorScope(dto.getScope());
            String source = normalizeExtractorSource(dto.getSource());
            String dedupeKey = extractorType + "::" + expression + "::" + targetVariable.trim() + "::" + scope + "::" + source;
            if (!extractorKeys.add(dedupeKey)) {
                continue;
            }

            // CREATE new extractor with auto-generated UUID
            PerformanceScriptExtractor extractor = PerformanceScriptExtractor.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(script.getId())
                .organizationId(script.getOrganizationId())
                .build();

            extractor.setStepId(step.getId());
            extractor.setSourceStepId(step.getId());
            extractor.setName(dto.getName() != null && !dto.getName().isBlank() ? dto.getName().trim() : "extractor-" + step.getStepOrder());
            extractor.setDescription(dto.getDescription());
            extractor.setExtractorType(extractorType);
            extractor.setExpression(expression);
            extractor.setSourcePath(!expression.isBlank() ? expression : "$");
            extractor.setIsGlobal(Boolean.FALSE);
            extractor.setTargetVariableName(targetVariable);
            extractor.setVariableName(targetVariable);
            extractor.setScope(scope);
            extractor.setSource(source);

            extractor = extractorRepository.save(extractor);
            log.debug("Saved extractor [{}] with fresh UUID for step [{}]", extractor.getId(), step.getId());
        }

        List<PerformanceScriptExtractorDto> responseItems = extractorRepository.findBySourceStepId(step.getId())
            .stream()
            .map(PerformanceScriptExtractorDto::fromEntity)
            .toList();
        requestStep.setExtractors(responseItems);
    }

    private void syncStepVariables(PerformanceScript script,
                                   PerformanceScriptStep step,
                                   PerformanceScriptStepDto requestStep,
                                   String currentUserId) {
        List<ScriptVariableDto> incoming = requestStep.getVariables();
        if (incoming == null) {
            return;
        }

        // Reemplazo total por step y deduplicación por key para evitar registros repetidos.
        List<PerformanceScriptVariable> existingStepVariables = variableRepository
            .findByScriptIdAndStepIdAndOrganizationIdOrderByCreatedAtAsc(script.getId(), step.getId(), script.getOrganizationId());
        if (!existingStepVariables.isEmpty()) {
            variableRepository.deleteAll(existingStepVariables);
        }

        Set<String> processedKeys = new HashSet<>();

        for (ScriptVariableDto dto : incoming) {
            if (dto == null) {
                log.debug("Variable null encontrada, saltando");
                continue;
            }
            
            if (dto.getKey() == null || dto.getKey().isBlank()) {
                log.warn("Variable con key vacio/null en step {} - requiere key válida para persistencia, saltando", step.getStepOrder());
                continue;
            }

            // Ignora variables de otros steps o globales enviadas accidentalmente dentro del request.
            if (dto.getStepId() != null && !dto.getStepId().isBlank() && !step.getId().equals(dto.getStepId())) {
                continue;
            }

            String normalizedKey = normalizeVariableKey(dto.getKey());
            String uniqueKey = normalizedKey.toLowerCase();
            if (!processedKeys.add(uniqueKey)) {
                continue;
            }

            PerformanceScriptVariable variable = PerformanceScriptVariable.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(script.getId())
                .organizationId(script.getOrganizationId())
                .createdBy(currentUserId)
                .build();

            variable.setStepId(step.getId());
            variable.setKey(normalizedKey);
            variable.setValue(dto.getValue());
            variable.setScope(dto.getScope() != null && !dto.getScope().isBlank() ? dto.getScope() : "step");
            variable.setUpdatedBy(currentUserId);

            variable = variableRepository.save(variable);
            log.debug("Saved variable [{}] for step [{}]", variable.getId(), step.getId());
        }

        List<ScriptVariableDto> responseItems = variableRepository
            .findByScriptIdAndStepIdAndOrganizationIdOrderByCreatedAtAsc(script.getId(), step.getId(), script.getOrganizationId())
            .stream()
            .map(ScriptVariableDto::fromEntity)
            .toList();
        requestStep.setVariables(responseItems);
    }

    private String resolvePath(PerformanceScript script, PerformanceScriptStepDto requestStep) {
        String candidate;
        if (requestStep.getUrl() != null && !requestStep.getUrl().isBlank()) {
            candidate = requestStep.getUrl();
        } else {
            candidate = requestStep.getPath();
        }

        if (candidate == null || candidate.isBlank()) {
            return "/";
        }

        String normalized = normalizeTemplateSyntax(candidate.trim());

        if (normalized.matches("(?i)^https?://.*") || normalized.contains("${")) {
            return normalized;
        }

        String scriptBase = script.getUrl();
        if (scriptBase != null && scriptBase.matches("(?i)^https?://.*") && !scriptBase.contains("${")) {
            if (scriptBase.endsWith("/") && normalized.startsWith("/")) {
                return scriptBase.substring(0, scriptBase.length() - 1) + normalized;
            }
            if (!scriptBase.endsWith("/") && !normalized.startsWith("/")) {
                return scriptBase + "/" + normalized;
            }
            return scriptBase + normalized;
        }

        return normalized;
    }

    private String writeJsonNode(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String normalizeExtractorScope(String rawScope) {
        if (rawScope == null || rawScope.isBlank()) {
            return "LOCAL";
        }
        String normalized = rawScope.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "LOCAL", "GLOBAL", "PROJECT" -> normalized;
            default -> "LOCAL";
        };
    }

    private String normalizeExtractorSource(String rawSource) {
        if (rawSource == null || rawSource.isBlank()) {
            return "BODY_JSONPATH";
        }
        String normalized = rawSource.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "BODY_JSONPATH", "BODY_REGEX", "HEADER", "STATUS_CODE", "COOKIE" -> normalized;
            default -> "BODY_JSONPATH";
        };
    }

    private String normalizeAssertionComparator(String rawComparator) {
        if (rawComparator == null || rawComparator.isBlank()) {
            return "equals";
        }

        String normalized = rawComparator.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "=", "==", "eq", "equals", "equal" -> "equals";
            case "contains", "contain" -> "contains";
            case "matches", "match", "regex", "regexp", "~" -> "matches";
            case "substring", "substr" -> "substring";
            case "!=", "<>", "not", "not_equals", "notequals" -> "not";
            case "or", "any" -> "or";
            default -> "equals";
        };
    }

    private String normalizeAssertionType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return "TEXT_RESPONSE";
        }

        String normalized = rawType.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "RESPONSE_CODE", "STATUS_CODE", "HTTP_STATUS", "CODE" -> "RESPONSE_CODE";
            case "TEXT_RESPONSE", "BODY_JSONPATH", "BODY_REGEX", "HEADER", "RESPONSE_TIME", "JSON_PATH_EXISTS", "TEXT", "BODY" -> "TEXT_RESPONSE";
            default -> "TEXT_RESPONSE";
        };
    }

    private String normalizeAssertionExpression(String rawExpression, String assertionType) {
        if (rawExpression != null && !rawExpression.isBlank()) {
            return rawExpression.trim();
        }
        return "RESPONSE_CODE".equalsIgnoreCase(assertionType) ? "response.status" : "response.body";
    }

    private String normalizeTemplateSyntax(String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        return value.replaceAll("\\{\\{([^}]+)}}", "\\${$1}");
    }

    private String normalizeVariableKey(String key) {
        if (key == null) {
            return null;
        }
        String normalized = key.trim();
        normalized = normalized.replaceAll("^\\$\\{([^}]+)}$", "$1");
        normalized = normalized.replaceAll("^\\{\\{([^}]+)}}$", "$1");
        return normalized.trim();
    }
}