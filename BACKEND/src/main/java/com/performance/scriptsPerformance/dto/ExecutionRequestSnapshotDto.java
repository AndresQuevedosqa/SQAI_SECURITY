package com.performance.scriptsPerformance.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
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
public class ExecutionRequestSnapshotDto {

    private String id;

    @JsonProperty("order")
    private Integer requestOrder;

    private String name;
    private String protocol;
    private String method;
    private String url;
    private Map<String, Object> headers;
    private String body;

    @JsonProperty("body_type")
    private String bodyType;

    private Map<String, Object> params;
    private List<AssertionSnapshotDto> assertions;

    @JsonProperty("think_time_ms")
    private Integer thinkTimeMs;

    private List<ExtractorSnapshotDto> extractors;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AssertionSnapshotDto {
        private String type;
        private String value;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ExtractorSnapshotDto {
        @JsonProperty("variable_name")
        private String variableName;

        @JsonProperty("extract_from")
        private String extractFrom;

        private String regex;

        @JsonProperty("match_no")
        private Integer matchNo;

        @JsonProperty("default_value")
        private String defaultValue;

        @JsonProperty("header_name")
        private String headerName;
    }
}