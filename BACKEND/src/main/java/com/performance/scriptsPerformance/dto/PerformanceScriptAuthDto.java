package com.performance.scriptsPerformance.dto;

import com.performance.scriptsPerformance.enums.AuthType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO para la autenticación de un script (sin exponer valores encriptados).
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class PerformanceScriptAuthDto {
    private String id;
    private AuthType authType;
    // authValueEncrypted NO se expone
    private String headerName;
    private String prefix;

    /**
     * Factory method para crear desde entidad ocultando valores sensibles.
     */
    public static PerformanceScriptAuthDto fromEntity(com.performance.scriptsPerformance.entity.PerformanceScriptAuth auth) {
        if (auth == null) {
            return null;
        }
        return PerformanceScriptAuthDto.builder()
            .id(auth.getId())
            .authType(auth.getAuthType())
            .headerName(auth.getHeaderName())
            .prefix(auth.getPrefix())
            .build();
    }
}
