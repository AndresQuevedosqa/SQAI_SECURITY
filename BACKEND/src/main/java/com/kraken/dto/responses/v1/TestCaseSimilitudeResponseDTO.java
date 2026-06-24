package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class TestCaseSimilitudeResponseDTO {
    private Output output;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Output {
        private List<TestCaseResult> test_cases;
        private int total_found;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TestCaseResult {
        @JsonAlias("test_case_id")
        private String test_automation_id;
        private List<FoundCase> found_cases;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FoundCase {
        private String test_case;
        private int similarity_percentage;
        private String similarity_summary;
    }
}
