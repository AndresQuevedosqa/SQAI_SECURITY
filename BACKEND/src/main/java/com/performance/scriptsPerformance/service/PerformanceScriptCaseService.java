package com.performance.scriptsPerformance.service;

import com.performance.scriptsPerformance.dto.CreateAssertionDto;
import com.performance.scriptsPerformance.dto.CreateExtractorDto;
import com.performance.scriptsPerformance.dto.CreateStepDto;
import com.performance.scriptsPerformance.dto.UpdateAssertionDto;
import com.performance.scriptsPerformance.dto.UpdateExtractorDto;
import com.performance.scriptsPerformance.dto.UpdateStepDto;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.entity.PerformanceScriptAssertion;
import com.performance.scriptsPerformance.entity.PerformanceScriptExtractor;
import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import com.performance.scriptsPerformance.exception.ScriptNotFoundException;
import com.performance.scriptsPerformance.exception.ScriptValidationException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceScriptAssertionRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptExtractorRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceScriptCaseService {

    private final PerformanceScriptRepository scriptRepository;
    private final PerformanceScriptStepRepository stepRepository;
    private final PerformanceScriptAssertionRepository assertionRepository;
    private final PerformanceScriptExtractorRepository extractorRepository;

    public PerformanceScriptStep addStep(String scriptId, CreateStepDto dto, String organizationId, String currentUserId) {
        PerformanceScript script = getScriptWithOwnership(scriptId, organizationId, currentUserId);

        if (dto == null || dto.getMethod() == null || dto.getMethod().isBlank() || dto.getPath() == null || dto.getPath().isBlank()) {
            throw new ScriptValidationException("Step invalido: method y path son obligatorios");
        }

        Integer stepOrder = dto.getStepOrder();
        if (stepOrder == null) {
            stepOrder = stepRepository.findMaxStepOrderByScriptId(scriptId).orElse(0) + 1;
        }

        PerformanceScriptStep step = PerformanceScriptStep.builder()
            .id(UUID.randomUUID().toString())
            .scriptId(script.getId())
            .organizationId(organizationId)
            .stepOrder(stepOrder)
            .name(dto.getName() != null ? dto.getName() : "step-" + stepOrder)
            .description(dto.getDescription())
            .method(dto.getMethod().trim().toUpperCase())
            .path(normalizeTemplateSyntax(dto.getPath()))
            .headersJson(normalizeTemplateSyntax(dto.getHeadersJson()))
            .queryParamsJson(normalizeTemplateSyntax(dto.getQueryParamsJson()))
            .bodyType(dto.getBodyType())
            .body(normalizeTemplateSyntax(dto.getBody()))
            .enabled(dto.getEnabled() == null ? Boolean.TRUE : dto.getEnabled())
            .preScript(dto.getPreScript())
            .postScript(dto.getPostScript())
            .createdBy(currentUserId)
            .updatedBy(currentUserId)
            .build();

        return stepRepository.save(step);
    }

    public PerformanceScriptStep editStep(String stepId, UpdateStepDto dto, String organizationId, String currentUserId) {
        PerformanceScriptStep step = stepRepository.findActiveById(stepId)
            .orElseThrow(() -> new ScriptValidationException("Step no encontrado: " + stepId));

        if (!organizationId.equals(step.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, stepId);
        }

        if (dto.getStepOrder() != null) {
            step.setStepOrder(dto.getStepOrder());
        }
        if (dto.getName() != null) {
            step.setName(dto.getName());
        }
        if (dto.getDescription() != null) {
            step.setDescription(dto.getDescription());
        }
        if (dto.getMethod() != null) {
            step.setMethod(dto.getMethod().trim().toUpperCase());
        }
        if (dto.getPath() != null) {
            step.setPath(normalizeTemplateSyntax(dto.getPath()));
        }
        if (dto.getHeadersJson() != null) {
            step.setHeadersJson(normalizeTemplateSyntax(dto.getHeadersJson()));
        }
        if (dto.getQueryParamsJson() != null) {
            step.setQueryParamsJson(normalizeTemplateSyntax(dto.getQueryParamsJson()));
        }
        if (dto.getBodyType() != null) {
            step.setBodyType(dto.getBodyType());
        }
        if (dto.getBody() != null) {
            step.setBody(normalizeTemplateSyntax(dto.getBody()));
        }
        if (dto.getEnabled() != null) {
            step.setEnabled(dto.getEnabled());
        }
        if (dto.getPreScript() != null) {
            step.setPreScript(dto.getPreScript());
        }
        if (dto.getPostScript() != null) {
            step.setPostScript(dto.getPostScript());
        }

        step.setUpdatedBy(currentUserId);
        step.setUpdatedAt(LocalDateTime.now());
        return stepRepository.save(step);
    }

    public void deleteStep(String stepId, String organizationId, String currentUserId) {
        PerformanceScriptStep step = stepRepository.findActiveById(stepId)
            .orElseThrow(() -> new ScriptValidationException("Step no encontrado: " + stepId));

        if (!organizationId.equals(step.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, stepId);
        }

        step.setDeletedAt(LocalDateTime.now());
        step.setUpdatedBy(currentUserId);
        stepRepository.save(step);
    }

    public List<PerformanceScriptStep> listSteps(String scriptId, String organizationId, String currentUserId) {
        getScriptWithOwnership(scriptId, organizationId, currentUserId);
        return stepRepository.findByScriptIdOrderByStepOrder(scriptId);
    }

    public PerformanceScriptAssertion addAssertion(String scriptId, CreateAssertionDto dto, String organizationId, String currentUserId) {
        PerformanceScript script = getScriptWithOwnership(scriptId, organizationId, currentUserId);

        String resolvedExpression = firstNonBlank(dto != null ? dto.getExpression() : null, dto != null ? dto.getField() : null);

        if (dto == null || dto.getAssertionType() == null || dto.getAssertionType().isBlank()
            || dto.getSourceStepId() == null || dto.getSourceStepId().isBlank()
            || resolvedExpression == null || resolvedExpression.isBlank()) {
            throw new ScriptValidationException("Assertion invalida: assertionType, sourceStepId y expression son obligatorios");
        }

        validateStepOwnership(dto.getSourceStepId(), organizationId, currentUserId);

        String resolvedComparator = normalizeAssertionComparator(firstNonBlank(dto.getComparator(), dto.getOperator()));
        String resolvedExpectedValue = firstNonBlank(dto.getExpectedValue(), dto.getValue());
        String normalizedAssertionType = normalizeAssertionType(dto.getAssertionType());
        String normalizedExpression = normalizeAssertionExpression(resolvedExpression, normalizedAssertionType);

        PerformanceScriptAssertion assertion = PerformanceScriptAssertion.builder()
            .id(UUID.randomUUID().toString())
            .scriptId(script.getId())
            .organizationId(organizationId)
            .name(dto.getName() != null ? dto.getName() : "assertion")
            .description(dto.getDescription())
            .assertionType(normalizedAssertionType)
            .stepId(dto.getSourceStepId())
            .sourceStepId(dto.getSourceStepId())
            .expression(normalizedExpression)
            .expectedValue(resolvedExpectedValue)
            .comparator(resolvedComparator)
            .build();

        return assertionRepository.save(assertion);
    }

    public PerformanceScriptAssertion editAssertion(String assertionId, UpdateAssertionDto dto, String organizationId, String currentUserId) {
        PerformanceScriptAssertion assertion = assertionRepository.findActiveById(assertionId)
            .orElseThrow(() -> new ScriptValidationException("Assertion no encontrada: " + assertionId));

        if (!organizationId.equals(assertion.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, assertionId);
        }

        if (dto.getName() != null) {
            assertion.setName(dto.getName());
        }
        if (dto.getDescription() != null) {
            assertion.setDescription(dto.getDescription());
        }
        if (dto.getAssertionType() != null) {
            assertion.setAssertionType(normalizeAssertionType(dto.getAssertionType()));
        }
        String resolvedExpression = firstNonBlank(dto.getExpression(), dto.getField());
        if (resolvedExpression != null) {
            assertion.setExpression(normalizeAssertionExpression(resolvedExpression, assertion.getAssertionType()));
        }
        String resolvedExpectedValue = firstNonBlank(dto.getExpectedValue(), dto.getValue());
        if (resolvedExpectedValue != null) {
            assertion.setExpectedValue(resolvedExpectedValue);
        }
        String resolvedComparator = normalizeAssertionComparator(firstNonBlank(dto.getComparator(), dto.getOperator()));
        if (resolvedComparator != null) {
            assertion.setComparator(resolvedComparator);
        }

        return assertionRepository.save(assertion);
    }

    public void deleteAssertion(String assertionId, String organizationId, String currentUserId) {
        PerformanceScriptAssertion assertion = assertionRepository.findActiveById(assertionId)
            .orElseThrow(() -> new ScriptValidationException("Assertion no encontrada: " + assertionId));

        if (!organizationId.equals(assertion.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, assertionId);
        }

        assertion.setDeletedAt(LocalDateTime.now());
        assertionRepository.save(assertion);
    }

    public List<PerformanceScriptAssertion> listAssertions(String scriptId, String organizationId, String currentUserId) {
        getScriptWithOwnership(scriptId, organizationId, currentUserId);
        return assertionRepository.findByScriptId(scriptId);
    }

    public PerformanceScriptExtractor addExtractor(String scriptId, CreateExtractorDto dto, String organizationId, String currentUserId) {
        PerformanceScript script = getScriptWithOwnership(scriptId, organizationId, currentUserId);

        String resolvedVariableName = firstNonBlank(dto != null ? dto.getVariableName() : null, dto != null ? dto.getTargetVariableName() : null);

        if (dto == null || dto.getExtractorType() == null || dto.getExtractorType().isBlank()
            || dto.getSourceStepId() == null || dto.getSourceStepId().isBlank()
            || resolvedVariableName == null || resolvedVariableName.isBlank()) {
            throw new ScriptValidationException("Extractor invalido: extractorType, sourceStepId y variableName/targetVariableName son obligatorios");
        }

        validateStepOwnership(dto.getSourceStepId(), organizationId, currentUserId);

        String normalizedTargetVariableName = resolvedVariableName.trim();
        String normalizedExpression = dto.getExpression() != null ? dto.getExpression() : "";
        String normalizedScope = normalizeExtractorScope(dto.getScope());
        String normalizedSource = normalizeExtractorSource(dto.getSource());

        PerformanceScriptExtractor extractor = PerformanceScriptExtractor.builder()
            .id(UUID.randomUUID().toString())
            .scriptId(script.getId())
            .organizationId(organizationId)
            .name(dto.getName() != null && !dto.getName().isBlank() ? dto.getName().trim() : "extractor")
            .description(dto.getDescription())
            .extractorType(dto.getExtractorType())
            .stepId(dto.getSourceStepId())
            .sourceStepId(dto.getSourceStepId())
            .expression(normalizedExpression)
            .targetVariableName(normalizedTargetVariableName)
            .variableName(normalizedTargetVariableName)
            .sourcePath(!normalizedExpression.isBlank() ? normalizedExpression : "$")
            .scope(normalizedScope)
            .source(normalizedSource)
            .isGlobal(Boolean.FALSE)
            .build();

        return extractorRepository.save(extractor);
    }

    public PerformanceScriptExtractor editExtractor(String extractorId, UpdateExtractorDto dto, String organizationId, String currentUserId) {
        PerformanceScriptExtractor extractor = extractorRepository.findActiveById(extractorId)
            .orElseThrow(() -> new ScriptValidationException("Extractor no encontrado: " + extractorId));

        if (!organizationId.equals(extractor.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, extractorId);
        }

        if (dto.getName() != null) {
            extractor.setName(dto.getName());
        }
        if (dto.getDescription() != null) {
            extractor.setDescription(dto.getDescription());
        }
        if (dto.getExtractorType() != null) {
            extractor.setExtractorType(dto.getExtractorType());
        }
        if (dto.getExpression() != null) {
            extractor.setExpression(dto.getExpression());
            extractor.setSourcePath(!dto.getExpression().isBlank() ? dto.getExpression() : "$");
        }
        if (dto.getTargetVariableName() != null) {
            String normalizedTargetVariableName = dto.getTargetVariableName().trim();
            extractor.setTargetVariableName(normalizedTargetVariableName);
            extractor.setVariableName(normalizedTargetVariableName);
        }
        if (dto.getVariableName() != null && !dto.getVariableName().isBlank()) {
            String normalizedVariableName = dto.getVariableName().trim();
            extractor.setVariableName(normalizedVariableName);
            extractor.setTargetVariableName(normalizedVariableName);
        }
        if (dto.getScope() != null) {
            extractor.setScope(normalizeExtractorScope(dto.getScope()));
        }
        if (dto.getSource() != null) {
            extractor.setSource(normalizeExtractorSource(dto.getSource()));
        }
        if (extractor.getSourcePath() == null || extractor.getSourcePath().isBlank()) {
            extractor.setSourcePath("$");
        }

        return extractorRepository.save(extractor);
    }

    public void deleteExtractor(String extractorId, String organizationId, String currentUserId) {
        PerformanceScriptExtractor extractor = extractorRepository.findActiveById(extractorId)
            .orElseThrow(() -> new ScriptValidationException("Extractor no encontrado: " + extractorId));

        if (!organizationId.equals(extractor.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, extractorId);
        }

        extractor.setDeletedAt(LocalDateTime.now());
        extractorRepository.save(extractor);
    }

    public List<PerformanceScriptExtractor> listExtractors(String scriptId, String organizationId, String currentUserId) {
        getScriptWithOwnership(scriptId, organizationId, currentUserId);
        return extractorRepository.findByScriptId(scriptId);
    }

    private PerformanceScript getScriptWithOwnership(String scriptId, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!organizationId.equals(script.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        return script;
    }

    private void validateStepOwnership(String stepId, String organizationId, String currentUserId) {
        PerformanceScriptStep step = stepRepository.findActiveById(stepId)
            .orElseThrow(() -> new ScriptValidationException("Step no encontrado: " + stepId));

        if (!organizationId.equals(step.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(currentUserId, stepId);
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
}
