package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO para la configuración HTTP de un script.
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class PerformanceScriptHttpConfigDto {
    private String id;
    private Integer timeoutMs;
    private Boolean followRedirects;
    private Boolean sslVerify;
    private Boolean keepAlive;

    /**
     * Factory method para crear desde entidad.
     */
    public static PerformanceScriptHttpConfigDto fromEntity(com.performance.scriptsPerformance.entity.PerformanceScriptHttpConfig config) {
        if (config == null) {
            return null;
        }
        return PerformanceScriptHttpConfigDto.builder()
            .id(config.getId())
            .timeoutMs(config.getTimeoutMs())
            .followRedirects(config.getFollowRedirects())
            .sslVerify(config.getSslVerify())
            .keepAlive(config.getKeepAlive())
            .build();
    }
}
