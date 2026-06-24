package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestCaseRequestDTO;
import com.kraken.dto.responses.v1.TestCaseResponseDTO;

import java.util.List;

public interface TestCaseServiceInterface {
    List<TestCaseResponseDTO> getAll();
    List<TestCaseResponseDTO> getAll(String businessSectorId, String testTypeId, String serviceId, String testStandardTransversalId, String word);
    TestCaseResponseDTO getById(String id);
    TestCaseResponseDTO create(TestCaseRequestDTO request);
    TestCaseResponseDTO update(String id, TestCaseRequestDTO request);
    TestCaseResponseDTO approve(String id);
    TestCaseResponseDTO disapprove(String id);
    void delete(String id);
    void deleteWithReason(String id, String reason);
    // Recomendación desde una respuesta de IA
    com.fasterxml.jackson.databind.node.ObjectNode recommend(String requestId, int index);
    List<TestCaseResponseDTO> getAllTestCases();
}
