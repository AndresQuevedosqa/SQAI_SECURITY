package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TestCasePrioritizeResponseDTO {
    private List<TestCaseResultDTO> test_cases;
    private Integer total;
    private Object grouped_by_priority;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TestCaseResultDTO {
        @JsonAlias("test_case_id")
        private String test_automation_id;
        private String test_case;
        private String priority;
        private String justification;
        }
    }
