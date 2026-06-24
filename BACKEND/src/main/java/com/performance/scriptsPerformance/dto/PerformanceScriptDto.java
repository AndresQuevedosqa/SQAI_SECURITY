package com.performance.scriptsPerformance.dto;

import com.performance.scriptsPerformance.enums.ScriptStatus;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * DTO para la respuesta de detalle de un script.
 * Contiene la estructura jerárquica: script padre con steps anidados,
 * y cada step contiene sus propias assertions, extractors, etc.
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class PerformanceScriptDto {
    private String id;
    private String name;
    private String description;
    private String method;
    private String url;
    private String scriptType;
    private Boolean testMode;
    private String environmentId;
    private String collectionId;
    private ScriptStatus status;
    private Integer version;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    
    // Relaciones anidadas: Steps con sus assertions/extractors incluidos
    private List<PerformanceScriptStepDto> steps;
    private List<ScriptVariableDto> variables;
    private PerformanceScriptAuthDto auth;
    private PerformanceScriptProxyDto proxy;
    private PerformanceScriptHttpConfigDto httpConfig;

    public static PerformanceScriptDto fromEntity(PerformanceScript entity) {
        if (entity == null) return null;
        
        List<PerformanceScriptStepDto> stepDtos = null;
        if (entity.getSteps() != null && !entity.getSteps().isEmpty()) {
            stepDtos = entity.getSteps().stream()
                    .map(PerformanceScriptStepDto::fromEntity)
                    .collect(Collectors.toList());
        }
        
        return PerformanceScriptDto.builder()
                .id(entity.getId())
                .name(entity.getName())
                .description(entity.getDescription())
                .method(entity.getMethod())
                .url(entity.getUrl())
                .scriptType(entity.getScriptType())
                .testMode(entity.getTestMode())
                .environmentId(entity.getEnvironmentId())
                .collectionId(entity.getCollectionId())
                .status(entity.getStatus())
                .version(entity.getVersion())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .deletedAt(entity.getDeletedAt())
                .steps(stepDtos)
                .build();
    }
}
