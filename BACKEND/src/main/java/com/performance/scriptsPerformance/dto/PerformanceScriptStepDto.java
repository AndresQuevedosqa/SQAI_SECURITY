package com.performance.scriptsPerformance.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DTO para representar un paso (request/step) dentro de un script de performance.
 * Contiene toda la información del request junto con sus assertions, extractors y variables asociados.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class PerformanceScriptStepDto {
    private String id;
    @JsonProperty("order")
    @JsonAlias("stepOrder")
    private Integer stepOrder;
    private String name;
    private String description;
    @JsonProperty("protocol")
    private String protocol;
    private String method;
    @JsonAlias({"request_url"})
    private String url;
    @JsonAlias({"request_path"})
    private String path;
    @JsonAlias({"headers_json"})
    private JsonNode headers;
    @JsonAlias({"params_json"})
    private JsonNode params;
    @JsonAlias({"query_params_json"})
    private JsonNode queryParams;
    @JsonProperty("body_type")
    @JsonAlias("bodyType")
    private String bodyType;
    private String body;
    @JsonProperty("think_time_ms")
    @JsonAlias("thinkTimeMs")
    private Integer thinkTimeMs;
    private Boolean enabled;
    private String preScript;
    private String postScript;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String createdBy;
    private String updatedBy;

    // Anidaciones: Assertions, Extractors y Auth específicos de este paso
    @JsonProperty("assertions")
    private List<PerformanceScriptAssertionDto> assertions;
    @JsonProperty("extractors")
    private List<PerformanceScriptExtractorDto> extractors;
    @JsonProperty("variables")
    private List<ScriptVariableDto> variables;
    @JsonProperty("step_auth")
    @JsonAlias("stepAuth")
    private PerformanceScriptStepAuthDto stepAuth;

    public static PerformanceScriptStepDto fromEntity(PerformanceScriptStep entity) {
        if (entity == null) return null;
        
        JsonNode headers = null;
        JsonNode queryParams = null;
        
        try {
            com.fasterxml.jackson.databind.ObjectMapper om = new com.fasterxml.jackson.databind.ObjectMapper();
            if (entity.getHeadersJson() != null && !entity.getHeadersJson().isEmpty()) {
                headers = om.readTree(entity.getHeadersJson());
            }
            if (entity.getQueryParamsJson() != null && !entity.getQueryParamsJson().isEmpty()) {
                queryParams = om.readTree(entity.getQueryParamsJson());
            }
        } catch (Exception e) {
            // Si falla parsear JSON, dejar como null
        }
        
        return PerformanceScriptStepDto.builder()
                .id(entity.getId())
                .stepOrder(entity.getStepOrder())
                .name(entity.getName())
                .description(entity.getDescription())
                .protocol("http")
                .method(entity.getMethod())
            .url(entity.getPath())
                .path(entity.getPath())
                .headers(headers)
            .params(queryParams)
                .queryParams(queryParams)
                .bodyType(entity.getBodyType())
                .body(entity.getBody())
                .thinkTimeMs(0)
                .enabled(entity.getEnabled())
                .preScript(entity.getPreScript())
                .postScript(entity.getPostScript())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
            .stepAuth(PerformanceScriptStepAuthDto.fromEntity(entity.getStepAuth()))
                .build();
    }
}
