package com.performance.scriptsPerformance.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.performance.scriptsPerformance.entity.PerformanceScriptAssertion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * DTO para representar una assertion (validación) de respuesta.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class PerformanceScriptAssertionDto {
    private String id;
    private String name;
    private String description;
    @JsonProperty("step_id")
    @JsonAlias("stepId")
    private String stepId;
    @JsonProperty("assertion_type")
    @JsonAlias("assertionType")
    private String assertionType;
    @JsonProperty("source_step_id")
    @JsonAlias("sourceStepId")
    private String sourceStepId;
    private String expression;
    @JsonProperty("expected_value")
    @JsonAlias("expectedValue")
    private String expectedValue;
    private String comparator;
    private String field;
    private String value;
    private String operator;
    @JsonProperty("created_at")
    @JsonAlias("createdAt")
    private LocalDateTime createdAt;
    @JsonProperty("updated_at")
    @JsonAlias("updatedAt")
    private LocalDateTime updatedAt;

    public static PerformanceScriptAssertionDto fromEntity(PerformanceScriptAssertion entity) {
        if (entity == null) return null;
        return PerformanceScriptAssertionDto.builder()
                .id(entity.getId())
                .name(entity.getName())
                .description(entity.getDescription())
            .stepId(entity.getStepId())
                .assertionType(canonicalAssertionType(entity.getAssertionType()))
                .sourceStepId(entity.getSourceStepId())
                .expression(entity.getExpression())
                .expectedValue(entity.getExpectedValue())
                .comparator(canonicalComparator(entity.getComparator()))
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private static String canonicalAssertionType(String rawType) {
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

    private static String canonicalComparator(String rawComparator) {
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
}
