package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JmeterHttpSamplerDto {

    private Integer order;
    private String name;
    private String method;
    private String path;
    private String body;
    private String bodyType;
    private Map<String, String> headers;
    private Map<String, String> queryParams;
    private Integer timeoutMs;
    private Boolean followRedirects;
    private Boolean useKeepAlive;
    private Boolean useSslVerify;

    /** Extractores JSON a aplicar sobre la respuesta de este step. */
    private List<JmeterExtractorDto> extractors;
}
