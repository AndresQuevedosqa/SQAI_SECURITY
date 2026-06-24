package com.kraken.services.v1;

import com.kraken.core.engine.selfhealing.HealeniumAvailabilityService;
import com.kraken.core.engine.EngineExecutor;
import com.kraken.dto.requests.v1.TestAutomationExecutionRequestDTO;
import com.kraken.dto.responses.v1.SelfHealingExecutionRecordResponseDTO;
import com.kraken.dto.responses.v1.SelfHealingEventDetailResponseDTO;
import com.kraken.dto.responses.v1.TestAutomationExecutionResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.SelfHealingEvent;
import com.kraken.models.TestAutomationExecution;
import com.kraken.models.TestAutomationExecution.ExecutionStatus;
import com.kraken.models.User;
import com.kraken.repositories.TestAutomationExecutionRepository;
import com.kraken.repositories.TestAutomationRepository;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
/**
 * Servicio para la gestión de ejecuciones de pruebas automatizadas
 * Implementa la interfaz y proporciona operaciones de negocio sobre las ejecuciones de pruebas, incluyendo creación, consulta y paginación de resultados.
 * Este servicio actúa como puente entre la capa de repositorios y los controladores,
 */

@Service
@RequiredArgsConstructor
public class TestAutomationExecutionService implements TestAutomationExecutionServiceInterface {
    private final TestAutomationExecutionRepository executionRepository;
    private final TestAutomationRepository testAutomationRepository;
    private final SecurityUtils securityUtils;
    private final HealeniumAvailabilityService healeniumAvailabilityService;
    private final SelfHealingAuditLogService selfHealingAuditLogService;
    private final SelfHealingExecutionRecordServiceInterface selfHealingExecutionRecordService;
    // private final EngineExecutor engineExecutor;
    private static final Logger logger = LoggerFactory.getLogger(EngineExecutor.class);

    @Override
    @Transactional(readOnly = true)
    public List<TestAutomationExecutionResponseDTO> getAllExecutions(int limitResult) {
        try {
            User currentUser = securityUtils.getCurrentAuthenticatedUser();
            String applicationId = currentUser.getProfile().getApplication().getId();
            int safeLimit;
            if (limitResult <= 0) {
                safeLimit = 30;
            } else {
                safeLimit = Math.min(limitResult, 30);
            }

            logger.debug("Requested limit: {}, Using safe limit: {} for application: {}",
                    limitResult, safeLimit, applicationId);
            List<TestAutomationExecution> executions = executionRepository
                    .findByTestAutomation_LibraryApplicationIdWithLimit(applicationId, safeLimit);

            logger.debug("Retrieved {} executions from database", executions.size());
            return executions.stream()
                    .map(this::mapToDTOWithoutLogs)
                    .collect(java.util.stream.Collectors.toList());

        } catch (Exception e) {
            logger.error("Error fetching executions with limit {}: {}", limitResult, e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TestAutomationExecutionResponseDTO> getAllExecutionsPaginated(int page, int size) {
        try {
            User currentUser = securityUtils.getCurrentAuthenticatedUser();
            String applicationId = currentUser.getProfile().getApplication().getId();
            String organizationId = currentUser.getProfile().getApplication().getOrganizationId();

            int safeSize = Math.min(size > 0 ? size : 30, 30);
            Pageable pageable = PageRequest.of(page, safeSize, Sort.by("createdAt").descending());

            logger.debug("Fetching executions page {} with size {} for application: {}",
                    page, safeSize, applicationId);

            Page<TestAutomationExecution> executionsPage = executionRepository
                    .findByTestAutomation_LibraryApplication_IdOrderByCreatedAtDesc(applicationId, pageable);

            logger.debug("Retrieved page {}/{} with {} executions",
                    executionsPage.getNumber() + 1, executionsPage.getTotalPages(),
                    executionsPage.getContent().size());

            return executionsPage.map(execution -> mapToDTOWithSelfHealingDetails(execution, organizationId));

        } catch (Exception e) {
            logger.error("Error fetching executions page {}: {}", page, e.getMessage(), e);
            return Page.empty();
        }
    }

        @Override
        @Transactional(readOnly = true)
        public Page<TestAutomationExecutionResponseDTO> getExecutionHistory(int page,
                                        int size,
                                        LocalDate fromDate,
                                        LocalDate toDate,
                                        String userFilter,
                                        String scriptFilter) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();

        int safeSize = Math.min(size > 0 ? size : 30, 30);
        Pageable pageable = PageRequest.of(page, safeSize, Sort.by("createdAt").descending());

        LocalDateTime fromDateTime = fromDate == null ? null : fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate == null ? null : toDate.plusDays(1).atStartOfDay();

        String normalizedUserFilter = normalizeFilter(userFilter);
        String normalizedScriptFilter = normalizeFilter(scriptFilter);

        Page<TestAutomationExecution> historyPage = executionRepository.findExecutionHistoryWithFilters(
            applicationId,
            fromDateTime,
            toDateTimeExclusive,
            normalizedUserFilter,
            normalizedScriptFilter,
            pageable);

        List<String> executionIds = historyPage.getContent().stream()
            .map(TestAutomationExecution::getId)
            .toList();

        Set<String> executionIdsWithHealing = executionIds.isEmpty()
            ? Set.of()
            : new HashSet<>(selfHealingAuditLogService.findExecutionIdsWithEvents(executionIds));

        return historyPage.map(execution -> mapToDTOForHistory(
            execution,
            executionIdsWithHealing.contains(execution.getId())));
        }

    @Override
    @Transactional
    public TestAutomationExecutionResponseDTO createExecution(TestAutomationExecutionRequestDTO request) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        TestAutomationExecution execution = new TestAutomationExecution();
        execution.setStatus(request.getStatus());
        execution.setComment(request.getComment());
        execution.setTestAutomation(testAutomationRepository.findById(request.getTestAutomationId())
                .orElseThrow(() -> new ResourceNotFoundException("Test automation not found")));
        // execution.setLogs(request.getLogs());
        // execution.setReport(request.getReport());
        execution.setEnvironmentTest(request.getEnvironmentTest());
        execution.setCreatedBy(currentUser.getId());

        TestAutomationExecution saved = executionRepository.save(execution);
        return mapToDTOWithoutLogs(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TestAutomationExecutionResponseDTO getExecutionById(String id) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String organizationId = currentUser != null
            && currentUser.getProfile() != null
            && currentUser.getProfile().getApplication() != null
                ? currentUser.getProfile().getApplication().getOrganizationId()
                : null;

        return executionRepository.findById(id)
            .map(execution -> mapToDTO(execution, organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Execution not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestAutomationExecutionResponseDTO> getExecutionsByTestAutomation(String testAutomationId) {
        return executionRepository.findByTestAutomationIdOrderByCreatedAtDesc(testAutomationId).stream()
                .map(this::mapToDTOWithLogs)
                .toList();
    }

    @Override
    @Transactional
    public TestAutomationExecutionResponseDTO updateExecution(String id, TestAutomationExecutionRequestDTO request) {
        TestAutomationExecution execution = executionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Execution not found"));

        execution.setStatus(request.getStatus());
        execution.setComment(request.getComment());
        // execution.setLogs(request.getLogs());
        // execution.setReport(request.getReport());
        if (request.getEnvironmentTest() != null) {
            execution.setEnvironmentTest(request.getEnvironmentTest());
        }

        TestAutomationExecution updated = executionRepository.save(execution);
        return mapToDTOWithoutLogs(updated);
    }
    /**
     * Servicio para la gestión de ejecuciones de pruebas automatizadas
     * Este bloque complementa la implementación anterior añadiendo operaciones de actualización y eliminación de ejecuciones, así como métodos privados
     * para mapear entidades a DTOs de respuesta.

     * Este asegura que las ejecuciones de pruebas sean gestionadas de manera completa: creación, consulta, actualización y eliminación
     * entidades a DTOs con o sin información detallada.
     */

    @Override
    @Transactional
    public void deleteExecution(String id) {
        executionRepository.deleteById(id);
    }

    @Override
    @Transactional
    public TestAutomationExecutionResponseDTO updateTestExecution(String id, String status, String logs,
            String report) {
        TestAutomationExecution execution = executionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Execution not found"));

        String logsContent = logs;
        String reportContent = report;

        // Si logsContent es una ruta de archivo local, leer el contenido del archivo
        if (logsContent != null && !logsContent.isEmpty() && !logsContent.startsWith("{")
                && !logsContent.startsWith("[")) {
            java.nio.file.Path logsPath = java.nio.file.Paths.get(logsContent);
            if (java.nio.file.Files.exists(logsPath)) {
                try {
                    logsContent = java.nio.file.Files.readString(logsPath, java.nio.charset.StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException("Failed to read logs from file path", e);
                }
            }
        }

        // Si reportContent es una ruta de archivo local, leer el contenido del archivo
        if (reportContent != null && !reportContent.isEmpty() && !reportContent.startsWith("{")
                && !reportContent.startsWith("[")) {
            java.nio.file.Path reportPath = java.nio.file.Paths.get(reportContent);
            if (java.nio.file.Files.exists(reportPath)) {
                try {
                    reportContent = java.nio.file.Files.readString(reportPath, java.nio.charset.StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException("Failed to read report from file path", e);
                }
            }
        }

        logger.info("param logs2: {}", logsContent);
        logger.info("param report2: {}", report);

        execution.setLogs(logsContent);
        execution.setReport(reportContent);

        execution.setStatus(ExecutionStatus.valueOf(status.toUpperCase()));
        TestAutomationExecution updated = executionRepository.save(execution);
        return mapToDTOWithoutLogs(updated);
    }

    private TestAutomationExecutionResponseDTO mapToDTO(TestAutomationExecution execution, String organizationId) {
        List<SelfHealingEventDetailResponseDTO> selfHealingEvents = organizationId == null || organizationId.isBlank()
                ? List.of()
                : selfHealingAuditLogService.findByExecutionIdAndOrganizationId(execution.getId(), organizationId)
                        .stream()
                        .map(this::mapSelfHealingEvent)
                        .toList();

        List<SelfHealingExecutionRecordResponseDTO> selfHealingExecutionRecords = selfHealingExecutionRecordService
            .getByExecutionId(execution.getId());

        return TestAutomationExecutionResponseDTO.builder()
                .id(execution.getId().toString())
                .status(execution.getStatus())
                .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                .selfHealingApplied(!selfHealingEvents.isEmpty())
                .comment(execution.getComment())
                .createdAt(execution.getCreatedAt())
                // .createdBy(execution.getCreatedBy())
                .createdBy(execution.getUser() != null ? execution.getUser().getUsername() : null) // Removed duplicate
                .testAutomationName(execution.getTestAutomation().getName())
                .testAutomationTitle(execution.getTestAutomation().getTitle())
                .environmentTest(execution.getEnvironmentTest())
                .logs(execution.getLogs())
                .selfHealingEvents(selfHealingEvents)
                .selfHealingExecutionRecords(selfHealingExecutionRecords)
                .build();
    }

    private TestAutomationExecutionResponseDTO mapToDTOWithoutLogs(TestAutomationExecution execution) {
        try {
            return TestAutomationExecutionResponseDTO.builder()
                    .id(execution.getId().toString())
                    .status(execution.getStatus())
                    .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                    .selfHealingApplied(false)
                    .comment(execution.getComment())
                    .createdAt(execution.getCreatedAt())
                    .createdBy(execution.getUser() != null ? execution.getUser().getUsername() : null)
                    .testAutomationName(execution.getTestAutomation().getName())
                    .testAutomationTitle(execution.getTestAutomation().getTitle())
                    .environmentTest(execution.getEnvironmentTest())
                    .logs(null)
                    .selfHealingEvents(List.of())
                    .selfHealingExecutionRecords(List.of())
                    .build();
        } catch (Exception e) {
            return TestAutomationExecutionResponseDTO.builder()
                    .id(execution.getId().toString())
                    .status(execution.getStatus())
                    .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                    .selfHealingApplied(false)
                    .comment("Error loading details")
                    .createdAt(execution.getCreatedAt())
                    .createdBy("Unknown")
                    .selfHealingEvents(List.of())
                    .selfHealingExecutionRecords(List.of())
                    .build();
        }
    }

    private TestAutomationExecutionResponseDTO mapToDTOWithLogs(TestAutomationExecution execution) {
        try {
            return TestAutomationExecutionResponseDTO.builder()
                    .id(execution.getId().toString())
                    .status(execution.getStatus())
                    .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                    .selfHealingApplied(false)
                    .comment(execution.getComment())
                    .createdAt(execution.getCreatedAt())
                    .createdBy(execution.getUser() != null ? execution.getUser().getUsername() : null)
                    .testAutomationName(execution.getTestAutomation().getName())
                    .testAutomationTitle(execution.getTestAutomation().getTitle())
                    .environmentTest(execution.getEnvironmentTest())
                    .logs(execution.getLogs())
                    .selfHealingEvents(List.of())
                    .selfHealingExecutionRecords(List.of())
                    .build();
        } catch (Exception e) {
            return TestAutomationExecutionResponseDTO.builder()
                    .id(execution.getId().toString())
                    .status(execution.getStatus())
                    .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                    .selfHealingApplied(false)
                    .comment("Error loading details")
                    .createdAt(execution.getCreatedAt())
                    .createdBy("Unknown")
                    .selfHealingEvents(List.of())
                    .selfHealingExecutionRecords(List.of())
                    .build();
        }
    }

    private SelfHealingEventDetailResponseDTO mapSelfHealingEvent(SelfHealingEvent event) {
        return SelfHealingEventDetailResponseDTO.builder()
                .status(normalizeEventStatus(event.getEventStatus()))
                .locatorOld(event.getLocatorOld())
                .locatorNew(event.getLocatorNew())
                .score(event.getScore())
                .strategy(event.getStrategy())
                .source(event.getSource())
                .createdAt(event.getCreatedAt())
                .build();
    }

    private String normalizeEventStatus(String status) {
        if (status == null || status.isBlank()) {
            return "healed";
        }
        String normalized = status.trim().toLowerCase();
        if ("healed".equals(normalized) || "warning".equals(normalized) || "failed".equals(normalized)) {
            return normalized;
        }
        return "healed";
    }

    private TestAutomationExecutionResponseDTO mapToDTOForHistory(TestAutomationExecution execution,
                                                                  boolean selfHealingApplied) {
        try {
            return TestAutomationExecutionResponseDTO.builder()
                    .id(execution.getId().toString())
                    .status(execution.getStatus())
                    .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                    .selfHealingApplied(selfHealingApplied)
                    .comment(execution.getComment())
                    .createdAt(execution.getCreatedAt())
                    .createdBy(execution.getUser() != null ? execution.getUser().getUsername() : null)
                    .testAutomationName(execution.getTestAutomation().getName())
                    .testAutomationTitle(execution.getTestAutomation().getTitle())
                    .environmentTest(execution.getEnvironmentTest())
                    .logs(null)
                    .selfHealingEvents(List.of())
                    .selfHealingExecutionRecords(List.of())
                    .build();
        } catch (Exception e) {
            return TestAutomationExecutionResponseDTO.builder()
                    .id(execution.getId().toString())
                    .status(execution.getStatus())
                    .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                    .selfHealingApplied(selfHealingApplied)
                    .comment("Error loading details")
                    .createdAt(execution.getCreatedAt())
                    .createdBy("Unknown")
                    .selfHealingEvents(List.of())
                    .selfHealingExecutionRecords(List.of())
                    .build();
        }
    }

    private TestAutomationExecutionResponseDTO mapToDTOWithSelfHealingDetails(TestAutomationExecution execution,
                                                                              String organizationId) {
        try {
            List<SelfHealingExecutionRecordResponseDTO> selfHealingExecutionRecords = selfHealingExecutionRecordService
                    .getByExecutionId(execution.getId());

            List<SelfHealingEventDetailResponseDTO> selfHealingEvents = organizationId == null || organizationId.isBlank()
                    ? List.of()
                    : selfHealingAuditLogService.findByExecutionIdAndOrganizationId(execution.getId(), organizationId)
                            .stream()
                            .map(this::mapSelfHealingEvent)
                            .toList();

            boolean selfHealingApplied = !selfHealingExecutionRecords.isEmpty() || !selfHealingEvents.isEmpty();

            return TestAutomationExecutionResponseDTO.builder()
                    .id(execution.getId().toString())
                    .status(execution.getStatus())
                    .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                    .selfHealingApplied(selfHealingApplied)
                    .comment(execution.getComment())
                    .createdAt(execution.getCreatedAt())
                    .createdBy(execution.getUser() != null ? execution.getUser().getUsername() : null)
                    .testAutomationName(execution.getTestAutomation().getName())
                    .testAutomationTitle(execution.getTestAutomation().getTitle())
                    .environmentTest(execution.getEnvironmentTest())
                    .logs(null)
                    .selfHealingEvents(selfHealingEvents)
                    .selfHealingExecutionRecords(selfHealingExecutionRecords)
                    .build();
        } catch (Exception e) {
            return mapToDTOWithoutLogs(execution);
        }
    }

    private String normalizeFilter(String filter) {
        if (filter == null || filter.isBlank()) {
            return null;
        }
        return filter.trim();
    }

}
