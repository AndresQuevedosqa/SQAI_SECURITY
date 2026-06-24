package com.kraken.core.engine;

import com.kraken.core.engine.selfhealing.SelfHealingPauseService;
import com.kraken.core.engine.selfhealing.SelfHealingSessionCacheService;
import com.kraken.core.engine.selfhealing.SelfHealingLocatorApplyService;
import com.kraken.core.engine.selfhealing.SelfHealingLocatorStagingService;
import com.kraken.core.engine.selfhealing.StagedHealedLocator;
import com.kraken.dto.responses.v1.SelfHealingResultDTO;
import com.kraken.dto.requests.v1.TestAutomationExecutionRequestDTO;
import com.kraken.dto.requests.v1.TestExecutionNotificationRequestDTO;
import com.kraken.dto.responses.v1.TestAutomationExecutionResponseDTO;
import com.kraken.models.Notification.ExecutionStatus;
import com.kraken.models.SelfHealingEvent;
import com.kraken.models.SelfHealingExecution.SelfHealingStatus;
import com.kraken.models.TestAutomationExecution;
import com.kraken.reports.CucumberReportGenerator;
import com.kraken.repositories.TestAutomationExecutionRepository;
import com.kraken.services.v1.NotificationService;
import com.kraken.services.v1.SelfHealingAuditLogService;
import com.kraken.services.v1.SelfHealingExecutionRecordServiceInterface;
import com.kraken.services.v1.TestAutomationExecutionServiceInterface;
import com.kraken.models.TestAutomation;
import com.kraken.tests.DriverManager;
import io.cucumber.core.cli.Main;
import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.File;
import java.nio.file.*;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Component
@RequiredArgsConstructor
public class EngineExecutor {
    private static final Logger logger = LoggerFactory.getLogger(EngineExecutor.class);
    private final NotificationService notificationService;
    private final TestAutomationExecutionServiceInterface executionService;
    private final TestAutomationExecutionRepository testCaseExecutionRepository;
    private final SelfHealingPauseService selfHealingPauseService;
    private final SelfHealingSessionCacheService selfHealingSessionCacheService;
    private final SelfHealingLocatorApplyService selfHealingLocatorApplyService;
    private final SelfHealingLocatorStagingService selfHealingLocatorStagingService;
    private final SelfHealingAuditLogService selfHealingAuditLogService;
    private final SelfHealingExecutionRecordServiceInterface selfHealingExecutionRecordService;

    @lombok.Builder
    @lombok.Getter
    public static class ExecutionRunResult {
        private final String executionId;
        private final TestAutomationExecution.ExecutionStatus status;
        private final boolean success;
        private final boolean selfHealingTriggered;
        private final boolean selfHealingApplied;
    }

    private record SelfHealingFinalizationResult(boolean triggered, boolean applied) {
    }

    // * Reemplaza los placeholders en el contenido dado */
    private String replacePlaceholders(String content) throws JsonProcessingException {
        if (content == null || content.isEmpty())
            return content;
        ObjectMapper mapper = new ObjectMapper();
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < content.length()) {
            int start = content.indexOf("{string=", i);
            int startInt = content.indexOf("{int=", i);
            if (start == -1 && startInt == -1) {
                out.append(content.substring(i));
                break;
            }
            int nextStart;
            boolean isString = true;
            if (start == -1) {
                nextStart = startInt;
                isString = false;
            } else if (startInt == -1) {
                nextStart = start;
                isString = true;
            } else {
                if (start < startInt) {
                    nextStart = start;
                    isString = true;
                } else {
                    nextStart = startInt;
                    isString = false;
                }
            }

            // append texto antes del placeholder
            out.append(content, i, nextStart);

            if (!isString) {
                // manejar {int=...}
                int pos = nextStart + "{int=".length();
                int end = content.indexOf('}', pos);
                if (end == -1)
                    end = content.length();
                String val = content.substring(pos, end).trim();
                out.append(val); // no comillas
                i = (end < content.length()) ? end + 1 : end;
                continue;
            }

            // manejar {string=...}
            int pos = nextStart + "{string=".length();

            // Verificar si es un array JSON [...]
            if (pos < content.length() && content.charAt(pos) == '[') {
                // Array JSON -> buscar cierre balanceado de corchetes
                int bracketCount = 0;
                int j = pos;
                for (; j < content.length(); j++) {
                    char c = content.charAt(j);
                    if (c == '[')
                        bracketCount++;
                    else if (c == ']') {
                        bracketCount--;
                        if (bracketCount == 0) {
                            j++; // j apunta justo después del ']' correspondiente
                            break;
                        }
                    }
                }
                int endPlaceholder = j;
                String inner = (endPlaceholder > pos) ? content.substring(pos, endPlaceholder) : "";
                String trimmedInner = inner.trim();

                // Validar JSON array
                try {
                    mapper.readTree(trimmedInner);
                } catch (JsonProcessingException jpe) {
                    String snippet = trimmedInner.length() > 200 ? trimmedInner.substring(0, 200) + "..."
                            : trimmedInner;
                    String msg = String.format("Malformed JSON array in placeholder {string=...}: %s (snippet: %s)",
                            jpe.getOriginalMessage(), snippet);
                    logger.error(msg, jpe);
                    throw jpe;
                }

                // Escapar y encerrar entre comillas
                out.append("\"").append(escapeForFeature(inner)).append("\"");
                i = endPlaceholder;
                // Si la siguiente posición es '}', avanzar para consumir el cierre del
                // placeholder
                if (i < content.length() && content.charAt(i) == '}')
                    i++;
            }
            // Verificar si es un objeto JSON {...}
            else if (pos < content.length() && content.charAt(pos) == '{') {
                // Objeto JSON -> buscar cierre balanceado de llaves
                int braceCount = 0;
                int j = pos;
                for (; j < content.length(); j++) {
                    char c = content.charAt(j);
                    if (c == '{')
                        braceCount++;
                    else if (c == '}') {
                        braceCount--;
                        if (braceCount == 0) {
                            j++; // j apunta justo después del '}' correspondiente
                            break;
                        }
                    }
                }
                int endPlaceholder = j;
                String inner = (endPlaceholder > pos) ? content.substring(pos, endPlaceholder) : "";
                String trimmedInner = inner.trim();

                // Validar JSON objeto
                try {
                    mapper.readTree(trimmedInner);
                } catch (JsonProcessingException jpe) {
                    String snippet = trimmedInner.length() > 200 ? trimmedInner.substring(0, 200) + "..."
                            : trimmedInner;
                    String msg = String.format("Malformed JSON object in placeholder {string=...}: %s (snippet: %s)",
                            jpe.getOriginalMessage(), snippet);
                    logger.error(msg, jpe);
                    throw jpe;
                }

                // Escapar y encerrar entre comillas
                out.append("\"").append(escapeForFeature(inner)).append("\"");
                i = endPlaceholder;
                // Si la siguiente posición es '}', avanzar para consumir el cierre del
                // placeholder
                if (i < content.length() && content.charAt(i) == '}')
                    i++;
            } else {
                // valor simple hasta el siguiente '}'
                int end = content.indexOf('}', pos);
                if (end == -1)
                    end = content.length();
                String val = content.substring(pos, end).trim();
                out.append("\"").append(escapeForFeature(val)).append("\"");
                i = (end < content.length()) ? end + 1 : end;
            }
        }
        return out.toString();
    }

    private String escapeForFeature(String s) {
        if (s == null)
            return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private void configureBrowserEnvironment(TestAutomation.TestAutomationType testType, String environmentTest) {
        if (testType != TestAutomation.TestAutomationType.WEB) {
            return;
        }
        if (environmentTest == null || environmentTest.isBlank()) {
            System.clearProperty("kraken.browser");
            logger.info("No environment specified; default browser configuration will be used for WEB test.");
            return;
        }
        // String normalized = environmentTest.toUpperCase(Locale.ROOT);
        String browser = "chrome";
        // if ("FIREFOX".equals(normalized)) {
        // browser = "firefox";
        // }
        System.setProperty("kraken.browser", browser);
        logger.info("Selenium Grid browser set to '{}' for current execution", browser);
    }

    public ExecutionRunResult executeTestAndReturn(String testName,
            String testAutomationId,
            String user,
            String environmentTest,
            TestAutomation.TestAutomationType testType) throws Exception {
        return executeTestAndReturn(testName, testAutomationId, user, environmentTest, testType, true);
        }

        public ExecutionRunResult executeTestAndReturn(String testName,
            String testAutomationId,
            String user,
            String environmentTest,
            TestAutomation.TestAutomationType testType,
            boolean selfHealingEnabled) throws Exception {
        logger.info("Executing Test Case: {} (environmentTest={})", testName, environmentTest);
        String testOutputDir = null;
        String executionId = null;
            boolean selfHealingFinalized = false;
        try {
            TestAutomationExecutionRequestDTO executionDTO = new TestAutomationExecutionRequestDTO();
            executionDTO.setTestAutomationId(testAutomationId);
            executionDTO.setStatus(TestAutomationExecution.ExecutionStatus.RUNNING);
            executionDTO.setComment("Execution started");
            executionDTO.setEnvironmentTest(environmentTest);

            TestAutomationExecutionResponseDTO execution = executionService.createExecution(executionDTO);
            executionId = execution.getId();
            DriverManager.setExecutionContext(executionId, testName);
            DriverManager.setSelfHealingEnabled(selfHealingEnabled);

            if (selfHealingPauseService.isPaused(execution.getId())) {
                logger.info("Execution {} is currently paused waiting for self-healing selection", execution.getId());
                return ExecutionRunResult.builder()
                        .executionId(execution.getId())
                        .status(TestAutomationExecution.ExecutionStatus.PAUSED_WAITING_SELECTION)
                        .success(false)
                        .selfHealingTriggered(true)
                        .selfHealingApplied(false)
                        .build();
            }

            if (testName.endsWith(".feature")) {
                testName = testName.substring(0, testName.length() - 8);
            }
            logger.info("Executing id: {}", execution);
            // Notificación de inicio - Asegurando el estado
            notificationService.createTestExecutionNotification(
                    TestExecutionNotificationRequestDTO.builder()
                            .executionId(execution.getId())
                            .testAutomationId(testName)
                            .executionStatus(ExecutionStatus.IN_PROGRESS) // Establecer explícitamente
                            .message("Ejecución iniciada por " + user)
                            .build());

            String originalPath = "/app/features/" + testName + ".feature";
            File featureFile = new File(originalPath);
            if (!featureFile.exists()) {
                throw new Exception("Feature file not found: " + featureFile.getAbsolutePath());
            }

            // 1) Leer el contenido original que tiene {string=...}/{int=...}

            String originalContent = Files.readString(featureFile.toPath());
            String transformedContent;
            try {
                // 2) Reemplazar solo en RAM, sin tocar el original
                transformedContent = replacePlaceholders(originalContent);
            } catch (JsonProcessingException badReq) {
                String msg = "Bad request while preparing test: " + badReq.getMessage();
                logger.error(msg, badReq);
                // Notificar fallo detallado pero continuar
                try {
                    notificationService.createTestExecutionNotification(
                        TestExecutionNotificationRequestDTO.builder()
                            .executionId(execution.getId())
                            .testAutomationId(testName)
                            .executionStatus(ExecutionStatus.FAILED)
                            .message(msg)
                            .build());
                } catch (Exception ignore) {
                    logger.debug("Failed to send failure notification: {}", ignore.getMessage());
                }
                // Generar reporte vacío para dejar rastro y retornar false
                generateReport("", testOutputDir);
                executionService.updateTestExecution(
                    execution.getId(),
                    TestAutomationExecution.ExecutionStatus.FAILED.name(),
                    null,
                    null);
                return ExecutionRunResult.builder()
                    .executionId(execution.getId())
                    .status(TestAutomationExecution.ExecutionStatus.FAILED)
                    .success(false)
                    .selfHealingTriggered(false)
                    .selfHealingApplied(false)
                    .build();
            }

            // 3) Crear un archivo temporal (por ejemplo en /tmp) con la versión "limpia"
            Path tempPath = Paths.get("/tmp", testName + "_temp.feature");
            Files.writeString(tempPath, transformedContent);

            // 4) Ejecutar Cucumber apuntando al archivo temporal
            testOutputDir = "/app/logs/" + testName;
            new File(testOutputDir).mkdirs();

            String logsFile = testOutputDir + "/execution.log";
            String jsonFile = testOutputDir + "/report.json";
            String htmlFile = testOutputDir + "/report.html";

            configureBrowserEnvironment(testType, environmentTest);

            String[] cucumberOptions = {
                    "--glue", "com.kraken.tests",
                    tempPath.toString(), // <<--- Importante: se usa el archivo temporal
                    "--plugin", "pretty:" + logsFile,
                    "--plugin", "usage:" + testOutputDir + "/usage.txt",
                    "--plugin", "json:" + jsonFile,
                    "--plugin", "html:" + htmlFile
            };

            int exitCode = Main.run(cucumberOptions, Thread.currentThread().getContextClassLoader());
            logger.info("Cucumber exitCode for test '{}': {}", testName, exitCode);

            boolean success = exitCode == 0;
            notificationService.createTestExecutionNotification(
                    TestExecutionNotificationRequestDTO.builder()
                            .executionId(execution.getId())
                            .testAutomationId(testName)
                            .executionStatus(ExecutionStatus.IN_PROGRESS) // Establecer explícitamente
                            .message("Generando reportes de ejecución")
                            .build());
            generateReport(jsonFile, testOutputDir);
            String logsPayload = null;
            if (Files.exists(Paths.get(logsFile))) {
                logsPayload = logsFile;
            } else {
                logger.warn("execution.log not found at: {}", logsFile);
            }

            String reportPayload = null;
            if (Files.exists(Paths.get(jsonFile))) {
                reportPayload = jsonFile;
            } else {
                logger.warn("report.json not found at: {}", jsonFile);
            }

            // Actualizar la ejecución con referencias a los archivos generados
            executionService.updateTestExecution(
                    execution.getId(),
                    success ? "PASSED" : "FAILED",
                    logsPayload,
                    reportPayload);

                SelfHealingFinalizationResult selfHealingResult = finalizeSelfHealingExecution(
                    execution.getId(),
                    success,
                    reportPayload,
                    logsPayload);
                selfHealingFinalized = true;

            // Notificación de resultado
            notificationService.createTestExecutionNotification(
                    TestExecutionNotificationRequestDTO.builder()
                            .executionId(execution.getId())
                            .testAutomationId(testName)
                            .executionStatus(success ? ExecutionStatus.COMPLETED : ExecutionStatus.FAILED)
                            .message(success ? "Prueba completada con éxito" : "Prueba falló durante la ejecución")
                            .build());

                        return ExecutionRunResult.builder()
                            .executionId(execution.getId())
                            .status(success ? TestAutomationExecution.ExecutionStatus.PASSED : TestAutomationExecution.ExecutionStatus.FAILED)
                            .success(success)
                            .selfHealingTriggered(selfHealingResult.triggered())
                            .selfHealingApplied(selfHealingResult.applied())
                            .build();
        } catch (ResponseStatusException rse) {
            // Re-lanzar errores HTTP ya mapeados
            if (executionId != null && !selfHealingPauseService.isPaused(executionId) && !selfHealingFinalized) {
                finalizeSelfHealingExecution(executionId, false, null, null);
            }
            logger.warn("Execution aborted with mapped HTTP error: {}", rse.getReason(), rse);
            throw rse;
        } catch (Exception e) {
            if (executionId != null && !selfHealingPauseService.isPaused(executionId) && !selfHealingFinalized) {
                finalizeSelfHealingExecution(executionId, false, null, null);
            }
            logger.error("Error during test execution: {}", e.getMessage(), e);
            throw new Exception("Error during test execution: " + e.getMessage(), e);
        } finally {
            DriverManager.clearExecutionContext();
            if (executionId != null && !selfHealingPauseService.isPaused(executionId)) {
                selfHealingLocatorStagingService.clear(executionId);
                selfHealingSessionCacheService.clearSession(executionId);
            }
            if (testType == TestAutomation.TestAutomationType.WEB) {
                System.clearProperty("kraken.browser");
            }
        }
    }

    private SelfHealingFinalizationResult finalizeSelfHealingExecution(String executionId,
                                                                       boolean success,
                                                                       String reportPayload,
                                                                       String logsPayload) {
        if (executionId == null || executionId.isBlank()) {
            return new SelfHealingFinalizationResult(false, false);
        }

        List<StagedHealedLocator> stagedLocators = selfHealingLocatorStagingService.getStaged(executionId);
        if (stagedLocators.isEmpty()) {
            return new SelfHealingFinalizationResult(false, false);
        }

        persistSelfHealingExecutionRecord(
                executionId,
                success,
                stagedLocators,
                reportPayload,
                logsPayload);

        List<SelfHealingEvent> persistedEvents = selfHealingAuditLogService.insertEvents(
                executionId,
                stagedLocators,
                success ? SelfHealingAuditLogService.STATUS_HEALED : SelfHealingAuditLogService.STATUS_FAILED);

        boolean scriptPersisted = selfHealingLocatorApplyService.applyStagedLocators(executionId);
        if (scriptPersisted) {
            selfHealingAuditLogService.publishScriptPersistedEvent(persistedEvents, stagedLocators.size());
        }

        return new SelfHealingFinalizationResult(true, scriptPersisted);
    }

    private void persistSelfHealingExecutionRecord(String executionId,
                                                   boolean success,
                                                   List<StagedHealedLocator> stagedLocators,
                                                   String reportPayload,
                                                   String logsPayload) {
        if (executionId == null || executionId.isBlank() || stagedLocators == null || stagedLocators.isEmpty()) {
            return;
        }

        List<String> locatorsOld = stagedLocators.stream()
                .map(StagedHealedLocator::getOriginalLocator)
                .filter(locator -> locator != null && !locator.isBlank())
                .toList();

        List<String> locatorsNew = stagedLocators.stream()
                .map(this::buildPersistedLocator)
                .filter(locator -> locator != null && !locator.isBlank())
                .toList();

        SelfHealingStatus status = success ? SelfHealingStatus.HEALED : SelfHealingStatus.FAILED;
        String reportContent = resolveArtifactContent(reportPayload, logsPayload);

        selfHealingExecutionRecordService.createAutomaticRecord(
            executionId,
            null,
                status,
                reportContent,
                locatorsOld,
                locatorsNew);
    }

    private String buildPersistedLocator(StagedHealedLocator stagedLocator) {
        if (stagedLocator == null) {
            return null;
        }

        String locatorType = stagedLocator.getHealedLocatorType();
        String locatorValue = stagedLocator.getHealedLocatorValue();
        if (locatorValue == null || locatorValue.isBlank()) {
            return null;
        }
        if (locatorType == null || locatorType.isBlank()) {
            return locatorValue;
        }
        return switch (locatorType.trim().toLowerCase(Locale.ROOT)) {
            case "id" -> "//*[@id='" + locatorValue + "']";
            case "name" -> "//*[@name='" + locatorValue + "']";
            case "css", "cssselector" -> locatorValue;
            case "xpath" -> locatorValue;
            default -> locatorValue;
        };
    }

    private String resolveArtifactContent(String preferredPath, String fallbackPath) {
        String content = readArtifactContent(preferredPath);
        if (content != null && !content.isBlank()) {
            return content;
        }
        return readArtifactContent(fallbackPath);
    }

    private String readArtifactContent(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }

        try {
            Path artifactPath = Paths.get(path);
            if (Files.exists(artifactPath)) {
                return Files.readString(artifactPath);
            }
        } catch (Exception e) {
            logger.warn("Could not read self-healing artifact content from {}: {}", path, e.getMessage());
        }
        return null;
    }

    public boolean shouldSkipAlreadyHealedStep(String executionId, String stepKey) {
        return selfHealingSessionCacheService.isAlreadyHealed(executionId, stepKey);
    }

    public void markStepAsHealed(String executionId, String stepKey) {
        selfHealingSessionCacheService.markHealed(executionId, stepKey);
    }

    public void clearHealedStepsCache(String executionId) {
        selfHealingSessionCacheService.clearSession(executionId);
    }

        public void pauseExecutionForSelfHealingSelection(String executionId,
                                  String testAutomationName,
                                  String reason,
                                  SelfHealingResultDTO pendingSelection) {
        selfHealingPauseService.pause(executionId, testAutomationName, reason, pendingSelection);

        executionService.updateTestExecution(
            executionId,
            TestAutomationExecution.ExecutionStatus.PAUSED_WAITING_SELECTION.name(),
            null,
            null);

        notificationService.createTestExecutionNotification(
            TestExecutionNotificationRequestDTO.builder()
                .executionId(executionId)
                .testAutomationId(testAutomationName)
                .executionStatus(ExecutionStatus.IN_PROGRESS)
                .message("Ejecución en pausa: se requiere selección manual de locator para continuar")
                .build());
        }

        public void resumeExecutionAfterSelfHealingSelection(String executionId,
                                 String testAutomationName) {
        selfHealingPauseService.resolve(executionId);

        notificationService.createTestExecutionNotification(
            TestExecutionNotificationRequestDTO.builder()
                .executionId(executionId)
                .testAutomationId(testAutomationName)
                .executionStatus(ExecutionStatus.IN_PROGRESS)
                .message("Selección manual aplicada: la ejecución puede continuar")
                .build());
        }

    private void generateReport(String jsonFile, String outputDir) {
        try {
            String htmlDirForExtended = outputDir + "/html";
            new File(htmlDirForExtended).mkdirs();
            CucumberReportGenerator.main(new String[] { jsonFile, "--output-directory", htmlDirForExtended });
            logger.info("Cucumber report generated successfully at: {}", htmlDirForExtended);

        } catch (Exception e) {
            logger.error("Error generating Cucumber report: {}", e.getMessage(), e);
        }
    }

    public String regenerateReportFromExecutionId(String testExecutionId) {
        try {
            // Buscar la ejecución por ID
            Optional<TestAutomationExecution> executionOpt = testCaseExecutionRepository.findById(testExecutionId);
            if (executionOpt.isEmpty()) {
                logger.warn("TestAutomationExecution not found for executionId: {}", testExecutionId);
                return "TestAutomationExecution not found for executionId: " + testExecutionId;
            }
            TestAutomation executionEntity = executionOpt.get().getTestAutomation();
            String testAutomationName = executionEntity.getName();
            if (testAutomationName.endsWith(".feature")) {
                testAutomationName = testAutomationName.substring(0, testAutomationName.length() - 8);
            }
            String testOutputDir = "/app/logs/" + testAutomationName;
            String jsonFile = testOutputDir + "/report.json";
            File jsonReport = new File(jsonFile);
            TestAutomationExecution execution = executionOpt.get();

            // Si el archivo no existe pero la ejecución tiene el reporte, lo escribimos
            if (execution.getReport() != null) {
                Files.createDirectories(Paths.get(testOutputDir));
                // Serialize the report map to JSON before writing
                String reportJson = new com.fasterxml.jackson.databind.ObjectMapper()
                        .writeValueAsString(execution.getReport());
                Files.writeString(jsonReport.toPath(), reportJson);
            }
            if (!jsonReport.exists()) {
                logger.warn("JSON report not found for executionId: {}", testExecutionId);
                return "JSON report not found for executionId: " + testExecutionId;
            }
            generateReport(jsonFile, testOutputDir);

            return testOutputDir.toString();
        } catch (Exception e) {
            logger.error("Failed to regenerate report for executionId {}: {}", testExecutionId, e.getMessage(), e);
            return "Failed to regenerate report for executionId: " + testExecutionId;
        }
    }

}
