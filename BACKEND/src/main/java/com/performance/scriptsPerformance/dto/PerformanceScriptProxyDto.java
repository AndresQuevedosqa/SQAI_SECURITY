package com.performance.scriptsPerformance.dto;

import com.performance.scriptsPerformance.enums.ProxyProtocol;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO para la configuración de proxy de un script (sin exponer password encriptado).
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class PerformanceScriptProxyDto {
    private String id;
    private String proxyHost;
    private Integer proxyPort;
    private ProxyProtocol protocol;
    private String username;
    // passwordEncrypted NO se expone

    /**
     * Factory method para crear desde entidad ocultando valores sensibles.
     */
    public static PerformanceScriptProxyDto fromEntity(com.performance.scriptsPerformance.entity.PerformanceScriptProxy proxy) {
        if (proxy == null) {
            return null;
        }
        return PerformanceScriptProxyDto.builder()
            .id(proxy.getId())
            .proxyHost(proxy.getProxyHost())
            .proxyPort(proxy.getProxyPort())
            .protocol(proxy.getProtocol())
            .username(proxy.getUsername())
            .build();
    }
}
