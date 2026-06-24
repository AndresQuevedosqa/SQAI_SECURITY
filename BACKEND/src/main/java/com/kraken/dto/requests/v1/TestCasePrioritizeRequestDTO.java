package com.kraken.dto.requests.v1;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@Data
public class TestCasePrioritizeRequestDTO {
    @JsonProperty("test_cases")
    private List<TestCaseDTO> test_cases;

    @Data
    public static class TestCaseDTO {
        private Long id;
        @JsonProperty("test-case-id")
        private String testCaseId;
        @JsonProperty("test_automation_id")
        private String test_automation_id;
        private String flow;
        private String title;
        private String detail;
        private String status;
        @JsonProperty("business_sector")
        private String business_sector;
        @JsonProperty("test_standard_transversal")
        private String test_standard_transversal;
        private String source;
        @JsonProperty("output_type_format")
        private String output_type_format;
    }
}
