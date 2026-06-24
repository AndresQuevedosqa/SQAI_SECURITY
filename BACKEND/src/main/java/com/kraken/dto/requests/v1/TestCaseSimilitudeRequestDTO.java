package com.kraken.dto.requests.v1;

import lombok.Data;
import java.util.List;

@Data
public class TestCaseSimilitudeRequestDTO {
    private List<TestCaseDTO> test_cases;

    @Data
    public static class TestCaseDTO {
        private Integer id;
        @com.fasterxml.jackson.annotation.JsonProperty("test-case-id")
        private String testCaseId;
        @com.fasterxml.jackson.annotation.JsonProperty("test_automation_id")
        private String test_automation_id;
        private String flow;
        private String title;
        private String detail;
        private String status;
        private String business_sector;
        private String test_standard_transversal;
        private String source;
        private String output_type_format;
        private String test_type;
        // Eliminar referencias a test_case_id, solo usar test_automation_id
    }
}
