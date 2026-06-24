package com.performance.scriptsPerformance.service;

import com.performance.scriptsPerformance.dto.CreateScriptVariableDto;
import com.performance.scriptsPerformance.dto.ScriptVariableDto;
import com.performance.scriptsPerformance.dto.UpdateScriptVariableDto;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import com.performance.scriptsPerformance.entity.PerformanceScriptVariable;
import com.performance.scriptsPerformance.exception.ScriptNotFoundException;
import com.performance.scriptsPerformance.exception.ScriptValidationException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptVariableRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceScriptVariableService {

    private static final Pattern JMETER_VAR_PATTERN = Pattern.compile("^\\$\\{([^}]+)}$");
    private static final Pattern DOUBLE_BRACE_VAR_PATTERN = Pattern.compile("^\\{\\{([^}]+)}}$");

    private final PerformanceScriptRepository scriptRepository;
    private final PerformanceScriptStepRepository stepRepository;
    private final PerformanceScriptVariableRepository variableRepository;

    public ScriptVariableDto createVariable(String scriptId,
                                            CreateScriptVariableDto request,
                                            String organizationId,
                                            String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!organizationId.equals(script.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        String normalizedKey = normalizeVariableKey(request.getKey());
        if (normalizedKey == null || normalizedKey.isBlank()) {
            throw new ScriptValidationException("La clave de la variable es obligatoria");
        }

        String stepId = request.getStepId();
        if (stepId != null && !stepId.isBlank()) {
            final String resolvedStepId = stepId;
            PerformanceScriptStep step = stepRepository.findActiveById(resolvedStepId)
                .orElseThrow(() -> new ScriptValidationException("Step no encontrado: " + resolvedStepId));

            if (!organizationId.equals(step.getOrganizationId()) || !scriptId.equals(step.getScriptId())) {
                throw new UnauthorizedScriptAccessException(currentUserId, stepId);
            }
        } else {
            stepId = null;
        }

        // Punto 1: unicidad de variable por request/step
        boolean duplicada = stepId != null
            ? variableRepository.existsByScriptIdAndStepIdAndKeyAndOrganizationId(scriptId, stepId, normalizedKey, organizationId)
            : variableRepository.existsByScriptIdAndStepIdIsNullAndKeyAndOrganizationId(scriptId, normalizedKey, organizationId);

        if (duplicada) {
            throw new ScriptValidationException("Ya existe una variable con la clave '" + normalizedKey + "' en este request/step. Use un nombre diferente.");
        }

        PerformanceScriptVariable variable = PerformanceScriptVariable.builder()
            .id(UUID.randomUUID().toString())
            .scriptId(scriptId)
            .stepId(stepId)
            .organizationId(organizationId)
            .key(normalizedKey)
            .value(request.getValue())
            .scope(request.getScope())
            .createdBy(currentUserId)
            .updatedBy(currentUserId)
            .build();

        return ScriptVariableDto.fromEntity(variableRepository.save(variable));
    }

    @Transactional(readOnly = true)
    public List<ScriptVariableDto> listVariables(String scriptId, String organizationId) {
        return variableRepository.findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(scriptId, organizationId)
            .stream()
            .map(ScriptVariableDto::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ScriptVariableDto> listVariablesByStep(String scriptId,
                                                       String stepId,
                                                       String organizationId,
                                                       String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!organizationId.equals(script.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        PerformanceScriptStep step = stepRepository.findActiveById(stepId)
            .orElseThrow(() -> new ScriptValidationException("Step no encontrado: " + stepId));

        if (!organizationId.equals(step.getOrganizationId()) || !scriptId.equals(step.getScriptId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, stepId);
        }

        return variableRepository.findByScriptIdAndStepIdAndOrganizationIdOrderByCreatedAtAsc(scriptId, stepId, organizationId)
            .stream()
            .map(ScriptVariableDto::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ScriptVariableDto> listRequestVariables(String scriptId, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!organizationId.equals(script.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        return variableRepository.findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(scriptId, organizationId)
            .stream()
            .filter(variable -> variable.getStepId() != null && !variable.getStepId().isBlank())
            .map(ScriptVariableDto::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public ScriptVariableDto getVariable(String variableId, String organizationId) {
        PerformanceScriptVariable variable = variableRepository.findByIdAndOrganizationId(variableId, organizationId)
            .orElseThrow(() -> new UnauthorizedScriptAccessException("Variable no encontrada o sin acceso"));

        return ScriptVariableDto.fromEntity(variable);
    }

    public ScriptVariableDto updateVariable(String variableId,
                                            UpdateScriptVariableDto request,
                                            String organizationId,
                                            String currentUserId) {
        PerformanceScriptVariable variable = variableRepository.findByIdAndOrganizationId(variableId, organizationId)
            .orElseThrow(() -> new UnauthorizedScriptAccessException("Variable no encontrada o sin acceso"));

        if (request == null) {
            throw new ScriptValidationException("Body de actualización de variable es obligatorio");
        }

        if (request.getScriptId() != null && !request.getScriptId().isBlank() && !request.getScriptId().equals(variable.getScriptId())) {
            throw new ScriptValidationException("El scriptId enviado no coincide con la variable a actualizar");
        }

        if (request.getStepId() != null) {
            if (!request.getStepId().isBlank()) {
                PerformanceScriptStep step = stepRepository.findActiveById(request.getStepId())
                    .orElseThrow(() -> new ScriptValidationException("Step no encontrado: " + request.getStepId()));

                if (!organizationId.equals(step.getOrganizationId()) || !variable.getScriptId().equals(step.getScriptId())) {
                    throw new UnauthorizedScriptAccessException(currentUserId, request.getStepId());
                }
                variable.setStepId(request.getStepId());
            } else {
                variable.setStepId(null);
            }
        }

        if (request.getKey() != null && !request.getKey().isBlank()) {
            variable.setKey(normalizeVariableKey(request.getKey()));
        }
        if (request.getValue() != null) {
            variable.setValue(request.getValue());
        }
        if (request.getScope() != null) {
            variable.setScope(request.getScope());
        }
        variable.setUpdatedBy(currentUserId);

        return ScriptVariableDto.fromEntity(variableRepository.save(variable));
    }

    private String normalizeVariableKey(String key) {
        if (key == null) {
            return null;
        }

        String normalized = key.trim();
        Matcher jmeter = JMETER_VAR_PATTERN.matcher(normalized);
        if (jmeter.matches()) {
            normalized = jmeter.group(1);
        }

        Matcher doubleBrace = DOUBLE_BRACE_VAR_PATTERN.matcher(normalized);
        if (doubleBrace.matches()) {
            normalized = doubleBrace.group(1);
        }

        return normalized.trim();
    }

    public void deleteVariable(String variableId, String organizationId) {
        PerformanceScriptVariable variable = variableRepository.findByIdAndOrganizationId(variableId, organizationId)
            .orElseThrow(() -> new UnauthorizedScriptAccessException("Variable no encontrada o sin acceso"));

        variableRepository.delete(variable);
    }
}
