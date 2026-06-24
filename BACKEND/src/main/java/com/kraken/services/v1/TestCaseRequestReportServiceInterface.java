package com.kraken.services.v1;

import com.kraken.dto.responses.v1.TestCaseRequestResponseDTO;

import java.time.LocalDate;
import java.util.List;

public interface TestCaseRequestReportServiceInterface {
    List<TestCaseRequestResponseDTO> getEffectiveness(LocalDate from, LocalDate to, String createdBy);
    List<TestCaseRequestResponseDTO> getQuality(LocalDate from, LocalDate to, String createdBy);
}

