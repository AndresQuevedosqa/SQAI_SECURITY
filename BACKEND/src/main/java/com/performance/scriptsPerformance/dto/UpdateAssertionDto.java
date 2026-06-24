package com.performance.scriptsPerformance.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@Builder
public class UpdateAssertionDto {
    private String name;
    private String description;
    @JsonProperty("assertion_type")
    @JsonAlias("assertionType")
    private String assertionType;
    private String expression;
    @JsonProperty("expected_value")
    @JsonAlias("expectedValue")
    private String expectedValue;
    private String comparator;
    private String field;
    private String value;
    private String operator;
}
