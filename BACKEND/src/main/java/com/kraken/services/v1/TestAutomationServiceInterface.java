package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestAutomationRequestDTO;
import com.kraken.dto.responses.v1.SelfHealingExecutionResponseDTO;
import com.kraken.dto.responses.v1.TestAutomationResponseDTO;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.kraken.controllers.v1.TestAutomationController.ExecutionMode;

import java.util.List;

public interface TestAutomationServiceInterface {
    // CRUD básicas
    List<TestAutomationResponseDTO> getAllTestAutomations();
    List<TestAutomationResponseDTO> getTestAutomationsByUser(String userId);
    List<TestAutomationResponseDTO> getTestAutomationsByLibraryView(String viewId);
    TestAutomationResponseDTO getTestAutomationById(String id);
    TestAutomationResponseDTO createTestAutomation(TestAutomationRequestDTO request);
    TestAutomationResponseDTO updateTestAutomation(String id, TestAutomationRequestDTO request);
    void deleteTestAutomation(String id);
    void updateTestAutomationStats(String id, Integer passed, Integer failed, Integer total);

    // Ejecución y reportes
    ResponseEntity<Resource> getHtmlReport(String testName);
    ResponseEntity<String> executeTest(String testName, ExecutionMode mode, String environmentTest);
    ResponseEntity<SelfHealingExecutionResponseDTO> executeTestWithSelfHealing(String testName, ExecutionMode mode, String environmentTest);
    ResponseEntity<String> getTestLogs(String testName);
    SseEmitter streamLogs(String testName);

    // Features
    ResponseEntity<String> createFeature(TestAutomationRequestDTO request);
    ResponseEntity<String> updateFeature(TestAutomationRequestDTO request);
    ResponseEntity<TestAutomationResponseDTO> readFeature(String testName);

    // AI
    ResponseEntity<TestAutomationResponseDTO> chatWithAI(TestAutomationRequestDTO request);

    // Steps
    ResponseEntity<List<TestAutomationResponseDTO.StepDefinitionDTO>> getStepsFromAnnotations(String type);

    ResponseEntity<Resource> regenerateReportFromExecutionId(String testAutomationId);
    boolean cancelExecution(String executionId);
}
