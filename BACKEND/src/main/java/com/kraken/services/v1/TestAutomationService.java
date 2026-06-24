package com.kraken.services.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.core.engine.EngineExecutor;
import com.kraken.core.engine.selfhealing.HealeniumAvailabilityService;
import com.kraken.dto.requests.v1.TestAutomationRequestDTO;
import com.kraken.dto.responses.v1.SelfHealingExecutionResponseDTO;
import com.kraken.dto.responses.v1.TestAutomationResponseDTO;
import com.kraken.dto.responses.v1.TestAutomationResponseDTO.StepDefinitionDTO;
import com.kraken.models.LibraryView;
import com.kraken.models.TestAutomation;
import com.kraken.models.User;
import com.kraken.repositories.LibraryViewRepository;
import com.kraken.repositories.TestAutomationRepository;
import com.kraken.utilities.SecurityUtils;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.kraken.models.TestAutomationExecution;
import com.kraken.repositories.TestAutomationExecutionRepository;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import com.kraken.controllers.v1.TestAutomationController.ExecutionMode;

/**
 * Servicio para la gestión de automatizaciones de pruebas
 * Implementa la interfaz y proporciona operaciones de negocio sobre las
 * automatizaciones de pruebas, incluyendo creación y consulta por distintos
 * criterios.
 */

@Service
@RequiredArgsConstructor
public class TestAutomationService implements TestAutomationServiceInterface {
    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(TestAutomationService.class);
    private final TestAutomationExecutionRepository executionRepository;

    private final TestAutomationRepository testAutomationRepository;
    // private final UserRepository userRepository;
    private final LibraryViewRepository libraryViewRepository;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final SecurityUtils securityUtils;
    // private final NotificationService notificationService;
    private final EngineExecutor engineExecutor;
    private final HealeniumAvailabilityService healeniumAvailabilityService;

    private static final ScheduledExecutorService LOG_POOL = Executors.newScheduledThreadPool(8);

    @Value("${openai.api.key}")
    private String openaiApiKey;

    @Value("${openai.organization.id}")
    private String orgId;

    @Value("${openai.model}")
    private String defaultModel;

    private static final String FEATURES_FOLDER = "/app/features";
    private static final Path STEPS_FILE_PATH = Paths.get("/app/features/WebTest.java");
    // private static final Map<String, TestAutomationResponseDTO> scoreboard = new
    // ConcurrentHashMap<>();

    @Override
    @Transactional(readOnly = true)
    public List<TestAutomationResponseDTO> getAllTestAutomations() {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();

        List<TestAutomation> automations = testAutomationRepository
                .findByLibraryApplication_IdAndDeletedAtIsNull(applicationId);

        return mapWithLiveCounts(automations);
    }

    /**
     * Mapea automatizaciones a DTO calculando Totales/Exitosos/Fallidos EN VIVO
     * desde {@code test_automation_executions}, en vez de los campos agregados
     * almacenados (que podían quedar desincronizados: contador > 0 sin filas de
     * ejecución, lo que dejaba el histórico vacío con contadores inflados).
     */
    private List<TestAutomationResponseDTO> mapWithLiveCounts(List<TestAutomation> automations) {
        if (automations == null || automations.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        List<String> ids = automations.stream()
                .map(TestAutomation::getId)
                .filter(java.util.Objects::nonNull)
                .toList();
        java.util.Map<String, int[]> counts = new java.util.HashMap<>();
        if (!ids.isEmpty()) {
            for (com.kraken.repositories.TestAutomationExecutionRepository.ExecutionCountProjection p
                    : executionRepository.countLiveByAutomationIds(ids)) {
                counts.put(p.getAutomationId(), new int[] { p.getTotal(), p.getPassed(), p.getFailed() });
            }
        }
        return automations.stream()
                .map(ta -> mapToDTO(ta, counts.get(ta.getId())))
                .collect(java.util.stream.Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestAutomationResponseDTO> getTestAutomationsByUser(String userId) {
        List<TestAutomation> automations = testAutomationRepository.findByUserId(userId);

        return mapWithLiveCounts(automations);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestAutomationResponseDTO> getTestAutomationsByLibraryView(String viewId) {
        List<TestAutomation> automations = testAutomationRepository.findByLibraryViewId(viewId);

        return mapWithLiveCounts(automations);
    }

    @Override
    @Transactional
    public TestAutomationResponseDTO createTestAutomation(TestAutomationRequestDTO testCaseDTO) {
        if (testCaseDTO.featureName() == null
                || !org.springframework.util.StringUtils.hasText(testCaseDTO.featureName())) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "featureName is required");
        }


        String normalizedName = testCaseDTO.featureName().trim();
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = user.getProfile().getApplication().getOrganizationId();
        boolean nameExists = !testAutomationRepository.findByNameAndOrganizationIdAndDeletedAtIsNull(normalizedName, orgId).isEmpty();
        if (nameExists) {
            throw new org.springframework.web.server.ResponseStatusException(
            HttpStatus.CONFLICT, "Ya existe una automatización con ese nombre en tu organización");
        }

        LibraryView libraryView = libraryViewRepository
            .findByNameAndLibraryApplicationId("Home", user.getProfile().getApplication().getId())
            .orElseThrow(() -> new RuntimeException("LibraryView not found with id: Default"));

        TestAutomation testAutomation = new TestAutomation();
        testAutomation.setName(normalizedName);
        testAutomation.setTitle(testCaseDTO.title());
        testAutomation.setType(testCaseDTO.type() != null ? testCaseDTO.type() : TestAutomation.TestAutomationType.WEB);
        testAutomation.setUser(user);
        testAutomation.setUserUpd(user);
        testAutomation.setLibraryView(libraryView);
        testAutomation.setLibraryApplication(user.getProfile().getApplication());

        TestAutomation saved = testAutomationRepository.save(testAutomation);
        return mapToDTO(saved);
    }

    /**
     * Segunda parte del servicio de automatizaciones de pruebas
     * Complementa la implementación anterior añadiendo operaciones de consulta,
     * actualización, estadísticas y eliminación lógica de automatizaciones de
     * pruebas.
     */

    @Override
    @Transactional(readOnly = true)
    public TestAutomationResponseDTO getTestAutomationById(String id) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        TestAutomation testAutomation = testAutomationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,
                        "TestAutomation not found"));

        String testOrgId = testAutomation.getLibraryApplication() != null
                ? testAutomation.getLibraryApplication().getOrganizationId()
                : null;
        boolean belongsToOrg = testOrgId == null || currentUser.getOrganizations().stream()
                .filter(uo -> uo.getDeletedAt() == null)
                .anyMatch(uo -> uo.getOrganization() != null && testOrgId.equals(uo.getOrganization().getId()));
        if (!belongsToOrg) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
        }

        return mapToDTO(testAutomation);
    }

    @Override
    @Transactional
    public TestAutomationResponseDTO updateTestAutomation(String id, TestAutomationRequestDTO testCaseDTO) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        TestAutomation existing = testAutomationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new RuntimeException("TestAutomation not found with id: " + id));

        if (testCaseDTO.featureName() != null) {
            existing.setName(testCaseDTO.featureName());
        }

        existing.setUserUpd(user);
        if (testCaseDTO.title() != null) {
            existing.setTitle(testCaseDTO.title());
        }

        // if (testCaseDTO.libraryViewId() != null) {
        // LibraryView libraryView =
        // libraryViewRepository.findById(testCaseDTO.libraryViewId())
        // .orElseThrow(() -> new RuntimeException("LibraryView not found with id: " +
        // testCaseDTO.libraryViewId()));
        // existing.setLibraryView(libraryView);
        // }

        TestAutomation updated = testAutomationRepository.save(existing);
        return mapToDTO(updated);
    }

    @Override
    @Transactional
    public void updateTestAutomationStats(String id, Integer passed, Integer failed, Integer total) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        TestAutomation testAutomation = testAutomationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new RuntimeException("TestAutomation not found with id: " + id));

        int currentPassed = testAutomation.getPassed();
        testAutomation.setPassed(currentPassed + passed);

        int currentFailed = testAutomation.getFailed();
        testAutomation.setFailed(currentFailed + failed);

        int currentTotal = testAutomation.getTotal();
        testAutomation.setTotal(currentTotal + 1);

        testAutomation.setUserUpd(user);
        testAutomationRepository.save(testAutomation);
    }

    @Override
    @Transactional
    public void deleteTestAutomation(String id) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();

        TestAutomation testAutomation = testAutomationRepository
                .findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND, "TestAutomation not found"));

        // Security: ensure user belongs to the test's organization (tenant)
        String testOrgId = testAutomation.getLibraryApplication() != null
                ? testAutomation.getLibraryApplication().getOrganizationId()
                : null;
        boolean belongsToOrg = testOrgId == null || currentUser.getOrganizations().stream()
                .filter(uo -> uo.getDeletedAt() == null)
                .anyMatch(uo -> uo.getOrganization() != null && testOrgId.equals(uo.getOrganization().getId()));
        if (!belongsToOrg) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
        }

        testAutomation.setDeletedAt(LocalDateTime.now());
        testAutomationRepository.save(testAutomation);

        // Best-effort cleanup of feature and logs
        String name = testAutomation.getName();
        try {
            // Feature file(s)
            Path f1 = Paths.get(FEATURES_FOLDER, name);
            Path f2 = name.endsWith(".feature") ? null : Paths.get(FEATURES_FOLDER, name + ".feature");
            deleteIfExistsQuietly(f1);
            if (f2 != null)
                deleteIfExistsQuietly(f2);

            // Logs: both file and directory variants
            deleteIfExistsQuietly(Paths.get("/app/logs/" + name + ".log"));
            deleteRecursivelyIfExists(Paths.get("/app/logs/" + name));
        } catch (Exception ignored) {
        }
    }

    private void deleteIfExistsQuietly(Path path) {
        try {
            if (path != null && Files.exists(path)) {
                Files.delete(path);
            }
        } catch (Exception ignored) {
        }
    }

    private void deleteRecursivelyIfExists(Path root) {
        try {
            if (root != null && Files.exists(root)) {
                Files.walk(root)
                        .sorted(java.util.Comparator.reverseOrder())
                        .forEach(p -> {
                            try {
                                Files.deleteIfExists(p);
                            } catch (Exception ignored) {
                            }
                        });
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * Tercera parte del servicio de automatizaciones de pruebas
     * Complementa la implementación añadiendo operaciones relacionadas con la
     * ejecución de pruebas, la obtención de reportes HTML y la lectura de logs.
     * 
     * Este bloque asegura que las automatizaciones de pruebas puedan ser
     * ejecutadas, sus resultados consultados en formato HTML y sus logs revisados,
     * proporcionando trazabilidad y control sobre las ejecuciones.
     */

    @Override
    public ResponseEntity<Resource> getHtmlReport(String testName) {
        if (testName.equals("overview")) {
            Path reportPath = Paths.get("/app/logs/overview-features.html");
            if (!Files.exists(reportPath)) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_HTML)
                    .body(new FileSystemResource(reportPath.toFile()));
        } else {
            if (testName.endsWith(".feature")) {
                testName = testName.substring(0, testName.length() - 8);
            }
            Path reportPath = Paths.get("/app/logs/" + testName + "/report.html");
            if (!Files.exists(reportPath)) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_HTML)
                    .body(new FileSystemResource(reportPath.toFile()));
        }
    }

    private ResponseEntity<String> executeTest(String testName, String environmentTest, boolean selfHealingEnabled) {
        logger.info("Iniciando test: {} (environmentTest={})", testName, environmentTest);
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = user.getProfile().getApplication().getOrganizationId();
        List<TestAutomation> testAutomations = testAutomationRepository.findByNameAndOrganizationIdAndDeletedAtIsNull(testName, orgId);
        if (testAutomations.isEmpty()) {
            throw new RuntimeException("TestAutomation not found with name in your organization: " + testName);
        }
        TestAutomation testAutomation = testAutomations.get(0);
        String normalizedEnvironment = normalizeEnvironment(environmentTest);
        if (testAutomation.getType() == TestAutomation.TestAutomationType.WEB) {
            ensureValidWebEnvironment(normalizedEnvironment);
        }

        try {
        EngineExecutor.ExecutionRunResult result = engineExecutor.executeTestAndReturn(
                    testName,
                    testAutomation.getId(),
                    user.getUsername(),
                    normalizedEnvironment,
                    testAutomation.getType(),
                    selfHealingEnabled);

            // updateScoreboard(testName, success);
            updateTestAutomationStats(testAutomation.getId(),
            result.isSuccess() ? 1 : 0,
            result.isSuccess() ? 0 : 1,
                    1); // Incrementar total siempre
        if (result.isSuccess()) {
        return ResponseEntity.ok("Test '" + testName + "' ejecutado correctamente.");
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body("Error ejecutando test: la ejecución finalizó con estado " + result.getStatus());
        } catch (Exception e) {
            // logger.error("Error ejecutando test '{}': {}", testName, e.getMessage(), e);
            // Notificación de error
            // notificationService.createTestExecutionNotification(
            // TestExecutionNotificationRequestDTO.builder()
            // .executionId(executionId)
            // .testCaseId(testName)
            // .executionStatus(ExecutionStatus.FAILED)
            // .message("Error ejecutando test: " + e.getMessage())
            // .build()
            // );
            // updateScoreboard(testName, false);
            updateTestAutomationStats(testAutomation.getId(),
                    0,
                    1,
                    1); // Incrementar total siempre
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error ejecutando test: " + e.getMessage());
        }
    }

    /**
     * Nueva sobrecarga que permite elegir el modo de ejecución.
     */
    @Override
    public ResponseEntity<String> executeTest(String testName, ExecutionMode mode, String environmentTest) {
        if (!org.springframework.util.StringUtils.hasText(environmentTest)) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "environmentTest is required");
        }
        // Si viene nulo o REMOTE → re-usa la lógica actual
        if (mode == null || mode == ExecutionMode.REMOTE) {
            return executeTest(testName, environmentTest, false);
        }

        // LOCAL_PENDING → marcar y devolver 202
        marcarComoPendiente(testName, environmentTest);
        return ResponseEntity
                .accepted()
                .body("Test '" + testName + "' quedó en cola para ejecución local");
    }

    @Override
    public ResponseEntity<SelfHealingExecutionResponseDTO> executeTestWithSelfHealing(String testName, ExecutionMode mode, String environmentTest) {
        if (!org.springframework.util.StringUtils.hasText(environmentTest)) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "environmentTest is required");
        }
        if (mode == null || mode == ExecutionMode.REMOTE) {
            return executeTestWithSelfHealingNow(testName, environmentTest);
        }

        marcarComoPendiente(testName, environmentTest);
        return ResponseEntity
                .accepted()
                .body(SelfHealingExecutionResponseDTO.builder()
                        .testName(testName)
                        .status(TestAutomationExecution.ExecutionStatus.PENDING)
                        .selfHealingEnabled(true)
                        .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                        .selfHealingTriggered(false)
                        .selfHealingApplied(false)
                        .message("Test '" + testName + "' quedó en cola para ejecución local con self-healing")
                        .build());
    }

    private ResponseEntity<SelfHealingExecutionResponseDTO> executeTestWithSelfHealingNow(String testName, String environmentTest) {
        logger.info("Iniciando test con self-healing: {} (environmentTest={})", testName, environmentTest);
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = user.getProfile().getApplication().getOrganizationId();
        List<TestAutomation> testAutomations = testAutomationRepository.findByNameAndOrganizationIdAndDeletedAtIsNull(testName, orgId);
        if (testAutomations.isEmpty()) {
            throw new RuntimeException("TestAutomation not found with name in your organization: " + testName);
        }

        TestAutomation testAutomation = testAutomations.get(0);
        String normalizedEnvironment = normalizeEnvironment(environmentTest);
        if (testAutomation.getType() == TestAutomation.TestAutomationType.WEB) {
            ensureValidWebEnvironment(normalizedEnvironment);
        }

        try {
            EngineExecutor.ExecutionRunResult result = engineExecutor.executeTestAndReturn(
                    testName,
                    testAutomation.getId(),
                    user.getUsername(),
                    normalizedEnvironment,
                    testAutomation.getType(),
                    true);

            updateTestAutomationStats(testAutomation.getId(),
                    result.isSuccess() ? 1 : 0,
                    result.isSuccess() ? 0 : 1,
                    1);

            HttpStatus status = result.isSuccess() ? HttpStatus.OK : HttpStatus.INTERNAL_SERVER_ERROR;
            return ResponseEntity.status(status)
                    .body(SelfHealingExecutionResponseDTO.builder()
                            .executionId(result.getExecutionId())
                            .testName(testName)
                            .status(result.getStatus())
                            .selfHealingEnabled(true)
                            .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                            .selfHealingTriggered(result.isSelfHealingTriggered())
                            .selfHealingApplied(result.isSelfHealingApplied())
                            .message(buildSelfHealingExecutionMessage(testName, result))
                            .build());
        } catch (Exception e) {
            updateTestAutomationStats(testAutomation.getId(), 0, 1, 1);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(SelfHealingExecutionResponseDTO.builder()
                            .testName(testName)
                            .status(TestAutomationExecution.ExecutionStatus.FAILED)
                            .selfHealingEnabled(true)
                            .selfHealingAvailable(healeniumAvailabilityService.isSelfHealingAvailable())
                            .selfHealingTriggered(false)
                            .selfHealingApplied(false)
                            .message("Error ejecutando test con self-healing: " + e.getMessage())
                            .build());
        }
    }

    private String buildSelfHealingExecutionMessage(String testName, EngineExecutor.ExecutionRunResult result) {
        if (result.isSuccess() && result.isSelfHealingApplied()) {
            return "Test '" + testName + "' ejecutado correctamente con self-healing aplicado.";
        }
        if (result.isSuccess()) {
            return "Test '" + testName + "' ejecutado correctamente. No fue necesario aplicar self-healing.";
        }
        if (result.isSelfHealingApplied()) {
            return "La ejecución de '" + testName + "' falló, pero las correcciones de self-healing sí se guardaron en el script.";
        }
        if (result.isSelfHealingTriggered()) {
            return "La ejecución de '" + testName + "' falló. Se intentó self-healing, pero no fue posible recuperarla.";
        }
        return "La ejecución de '" + testName + "' falló sin aplicar self-healing.";
    }

    // Stub para marcar como pendiente (pendiente de implementar persistencia/cola
    // real)
    private void marcarComoPendiente(String testName, String environmentTest) {
        logger.info("⚠️  (stub) Test '{}' marcado como PENDING-LOCAL (environmentTest={})", testName, environmentTest);
    }

    @Override
    public ResponseEntity<String> getTestLogs(String testName) {
        if (testName.endsWith(".feature")) {
            testName = testName.substring(0, testName.length() - 8);
        }
        Path logsPath = Paths.get("/app/logs/" + testName + ".log");
        if (!Files.exists(logsPath)) {
            return ResponseEntity.ok("No hay logs para este test o no se encontró el archivo.");
        }
        try {
            return ResponseEntity.ok(Files.readString(logsPath));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error leyendo logs: " + e.getMessage());
        }
    }

    /**
     * Cuarta parte del servicio de automatizaciones de pruebas
     * Complementa la implementación añadiendo operaciones relacionadas con el
     * streaming de logs en tiempo real y la gestión de archivos(crear, actualizar y
     * leer).
     * 
     * Este bloque asegura que las automatizaciones de pruebas puedan ser
     * gestionadas de manera integral: transmisión de logs en tiempo real, creación
     * y mantenimiento de archivos de definición de pruebas,
     * y lectura estructurada de escenarios y pasos.
     */

    @Override
    public SseEmitter streamLogs(String testName) {
        if (testName.endsWith(".feature")) {
            testName = testName.substring(0, testName.length() - 8);
        }

        Path logsFile = Paths.get("/app/logs/" + testName + "/execution.log");

        // Mantiene tu timeout de 10 minutos
        SseEmitter emitter = new SseEmitter(10 * 60 * 1000L);

        // Variables internas por conexión
        final long[] lastSize = { 0 };
        final long[] lastHeartbeat = { System.currentTimeMillis() };

        // Retry config
        final int maxRetries = 3;
        final long retryDelayMs = 500L;

        //Variable para controlar el timeout global
        final LocalDateTime start = LocalDateTime.now();

        // Mantener el último step detectado entre lecturas para parear con errores
        final String[] lastDetectedStep = { null };
        // Flag para indicar si el paso actual tiene localizadores (xpath, id, css, etc.)
        final boolean[] lastStepHasLocator = { false };
        // Flag para evitar re-emitir errores durante el stack trace de un error ya emitido
        final boolean[] inErrorBlock = { false };

        // Palabras clave típicas de error de Cucumber/Selenium
        final List<String> errorKeywords = Arrays.asList(
                "FAILED", "Exception", "NoSuchElementException", "Step failed", "Undefined step", "Error", "AssertionError", "TimeoutException",
                "WebDriverException", "ERR_CONNECTION_REFUSED", "ERR_CONNECTION_TIMED_OUT", "ERR_NAME_NOT_RESOLVED",
                "ERR_CONNECTION_RESET", "ERR_SSL_PROTOCOL_ERROR", "ERR_CERT_AUTHORITY_INVALID",
                "UnreachableBrowserException", "SessionNotCreatedException", "ERR_INTERNET_DISCONNECTED");

        // Palabras clave específicas de errores de conexión/WebDriver para self-healing
        final List<String> connectionErrorKeywords = Arrays.asList(
                "WebDriverException", "ERR_CONNECTION_REFUSED", "ERR_CONNECTION_TIMED_OUT",
                "ERR_NAME_NOT_RESOLVED", "ERR_CONNECTION_RESET", "ERR_SSL_PROTOCOL_ERROR",
                "ERR_CERT_AUTHORITY_INVALID", "ERR_INTERNET_DISCONNECTED",
                "UnreachableBrowserException", "SessionNotCreatedException");

        // Palabras clave de errores de localizador para self-healing
        final List<String> locatorErrorKeywords = Arrays.asList(
                "NoSuchElementException", "TimeoutException", "ElementNotInteractableException",
                "StaleElementReferenceException", "ElementClickInterceptedException");

        Runnable task = () -> {
            int attempt = 0;
            boolean success = false;
            Exception lastException = null;
            while (attempt < maxRetries && !success) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));

                    if (System.currentTimeMillis() - lastHeartbeat[0] > 20000) {
                        emitter.send(SseEmitter.event().data(""));
                        lastHeartbeat[0] = System.currentTimeMillis();
                    }

                    //Cierre automático por timeout global (5 minutos)
                    if (Duration.between(start, LocalDateTime.now()).toMinutes() >= 5) {
                        emitter.send(SseEmitter.event().data("Timeout alcanzado, cerrando conexión."));
                        emitter.complete();
                        return;
                    }

                    if (!Files.exists(logsFile)) {
                        // No cerrar, solo esperar hasta timeout global
                        return;
                    }

                    long fileSize = Files.size(logsFile);

                    if (fileSize > lastSize[0]) {
                        try (FileChannel channel = FileChannel.open(logsFile, StandardOpenOption.READ)) {
                            channel.position(lastSize[0]);
                            long bytesToRead = fileSize - lastSize[0];
                            ByteBuffer buffer = ByteBuffer.allocate((int) bytesToRead);
                            channel.read(buffer);
                            String newLog = new String(buffer.array());
                            emitter.send(new String(buffer.array()));

                            // === SELF-HEALING: Detectar errores (envuelto en try-catch para NO afectar streaming) ===
                            try {
                                String[] lines = newLog.split("\\r?\\n");
                                for (int i = 0; i < lines.length; i++) {
                                    String trimmedLine = lines[i].trim();

                                    // Ignorar líneas vacías o de stack trace/metadata
                                    if (trimmedLine.isEmpty()
                                            || lines[i].startsWith("\t")
                                            || trimmedLine.startsWith("at ")
                                            || trimmedLine.startsWith("✽.")
                                            || trimmedLine.startsWith("(Session info:")
                                            || trimmedLine.startsWith("Build info:")
                                            || trimmedLine.startsWith("System info:")
                                            || trimmedLine.startsWith("Driver info:")
                                            || trimmedLine.startsWith("Command:")
                                            || trimmedLine.startsWith("Capabilities")
                                            || trimmedLine.startsWith("Session ID:")
                                            || trimmedLine.startsWith("Caused by:")
                                            || trimmedLine.contains(".java:")
                                            || trimmedLine.contains("(file:")) {
                                        continue;
                                    }

                                    // 1) Detectar steps válidos de Cucumber (formato: GivenTexto / WhenTexto / etc.)
                                    boolean isStep = trimmedLine.matches("^(Given|When|Then|And)\\S.*")
                                            || trimmedLine.matches(".*en el elemento con (xpath|css|id|name|class).*\".*\".*")
                                            || trimmedLine.matches(".*(?:Abro el navegador en|navego a|Navego a la URL|abro la URL).*\".*\".*");

                                    if (isStep) {
                                        inErrorBlock[0] = false;
                                        lastDetectedStep[0] = trimmedLine;
                                        
                                        // Detectar si el paso actual contiene patrones específicos de localizadores
                                        // - Escribo {string} en el elemento con xpath {string}
                                        // - Escribo {string} en el elemento con id {string}
                                        // - Doy click en el elemento con xpath {string}
                                        lastStepHasLocator[0] = trimmedLine.contains("en el elemento con xpath") 
                                                || trimmedLine.contains("en el elemento con id")
                                                || trimmedLine.contains("Doy click en el elemento con xpath");
                                        
                                        continue;
                                    }

                                    // Si ya estamos en bloque de error, ignorar hasta el próximo step
                                    if (inErrorBlock[0]) {
                                        continue;
                                    }

                                    // 2) Detectar errores de conexión/WebDriver (sin self-healing para estos)
                                    for (String keyword : connectionErrorKeywords) {
                                        if (trimmedLine.contains(keyword)) {
                                            inErrorBlock[0] = true;
                                            Map<String, String> errorJson = new HashMap<>();
                                            errorJson.put("step", lastDetectedStep[0] != null ? lastDetectedStep[0] : "unknown");
                                            errorJson.put("error", trimmedLine);
                                            errorJson.put("type", "connection");
                                            emitter.send(SseEmitter.event().name("connection-error")
                                                    .data(objectMapper.writeValueAsString(errorJson)));
                                            break;
                                        }
                                    }
                                    if (inErrorBlock[0]) continue;

                                    // 3) Detectar errores de localizador - SOLO si el paso anterior tiene localizadores
                                    // Esto habilita el self-healing en el front solo cuando es necesario
                                    if (lastStepHasLocator[0]) {
                                        for (String keyword : locatorErrorKeywords) {
                                            if (trimmedLine.contains(keyword)) {
                                                inErrorBlock[0] = true;
                                                Map<String, String> errorJson = new HashMap<>();
                                                errorJson.put("step", lastDetectedStep[0] != null ? lastDetectedStep[0] : "unknown");
                                                errorJson.put("error", trimmedLine);
                                                errorJson.put("type", "locator");
                                                errorJson.put("selfHealingEnabled", "true");
                                                emitter.send(SseEmitter.event().name("locator-error")
                                                        .data(objectMapper.writeValueAsString(errorJson)));
                                                break;
                                            }
                                        }
                                    }
                                }
                            } catch (Exception selfHealingEx) {
                                // Silenciar: la detección de errores NUNCA debe afectar el streaming de logs
                                logger.debug("Self-healing detection error (ignored): {}", selfHealingEx.getMessage());
                            }
                            // === FIN SELF-HEALING ===

                            // Detectar error típico y emitir evento SSE especial
                            for (String keyword : errorKeywords) {
                                if (newLog.contains(keyword)) {
                                    emitter.send(SseEmitter.event().name("error").data("error"));
                                    break;
                                }
                            }

                            //Cierre automático si se detecta "EXECUTION_FINISHED"
                            if (newLog.contains("EXECUTION_FINISHED")) {
                                emitter.send(SseEmitter.event().data("Ejecución finalizada, cerrando conexión."));
                                emitter.complete();
                                return;
                            }
                        }
                        lastSize[0] = fileSize;
                    }
                    success = true;
                } catch (IOException clientClosed) {
                    emitter.complete();
                    throw new CancellationException();
                } catch (Exception e) {
                    lastException = e;
                    attempt++;
                    if (attempt < maxRetries) {
                        try {
                            Thread.sleep(retryDelayMs);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }
            }
            if (!success && lastException != null) {
                try {
                    emitter.send(SseEmitter.event().name("error").data(
                            "Error en streamLogs tras " + maxRetries + " intentos: " + lastException.getMessage()));
                } catch (Exception ignored) {
                }
                emitter.completeWithError(lastException);
                throw new CancellationException();
            }
        };

    /*public SseEmitter streamLogs(String testName) {
        if (testName.endsWith(".feature")) {
            testName = testName.substring(0, testName.length() - 8);
        }

        Path logsFile = Paths.get("/app/logs/" + testName + "/execution.log");

        // Mantiene tu timeout de 10 minutos
        SseEmitter emitter = new SseEmitter(10 * 60 * 1000L);

        // Variables internas por conexión
        final long[] lastSize = { 0 };
        final long[] lastHeartbeat = { System.currentTimeMillis() };

        // Retry config
        final int maxRetries = 3;
        final long retryDelayMs = 500L;

        //Variable para controlar el timeout global
        final LocalDateTime start = LocalDateTime.now();

        Runnable task = () -> {
            int attempt = 0;
            boolean success = false;
            Exception lastException = null;
            while (attempt < maxRetries && !success) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));

                    if (System.currentTimeMillis() - lastHeartbeat[0] > 20000) {
                        emitter.send(SseEmitter.event().data(""));
                        lastHeartbeat[0] = System.currentTimeMillis();
                    }

                    //Cierre automático por timeout global (5 minutos)
                    if (Duration.between(start, LocalDateTime.now()).toMinutes() >= 5) {
                        emitter.send(SseEmitter.event().data("Timeout alcanzado, cerrando conexión."));
                        emitter.complete();
                        return;
                    }

                    if (!Files.exists(logsFile)) {
                        // No cerrar, solo esperar hasta timeout global
                        return;
                    }

                    long fileSize = Files.size(logsFile);

                    if (fileSize > lastSize[0]) {
                        try (FileChannel channel = FileChannel.open(logsFile, StandardOpenOption.READ)) {
                            channel.position(lastSize[0]);
                            long bytesToRead = fileSize - lastSize[0];
                            ByteBuffer buffer = ByteBuffer.allocate((int) bytesToRead);
                            channel.read(buffer);
                            String newLog = new String(buffer.array());
                            emitter.send(new String(buffer.array()));

                            //Cierre automático si se detecta "EXECUTION_FINISHED"
                            if (newLog.contains("EXECUTION_FINISHED")) {
                                emitter.send(SseEmitter.event().data("Ejecución finalizada, cerrando conexión."));
                                emitter.complete();
                                return;
                            }
                        }
                        lastSize[0] = fileSize;
                    }
                    success = true;
                } catch (IOException clientClosed) {
                    emitter.complete();
                    throw new CancellationException();
                } catch (Exception e) {
                    lastException = e;
                    attempt++;
                    if (attempt < maxRetries) {
                        try {
                            Thread.sleep(retryDelayMs);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }
            }
            if (!success && lastException != null) {
                try {
                    emitter.send(SseEmitter.event().name("error").data(
                            "Error en streamLogs tras " + maxRetries + " intentos: " + lastException.getMessage()));
                } catch (Exception ignored) {
                }
                emitter.completeWithError(lastException);
                throw new CancellationException();
            }
        };*/

        // -------------- EJECUCIÓN PROGRAMADA (SIN while(true)) --------------
        ScheduledFuture<?> future = LOG_POOL.scheduleAtFixedRate(task, 0, 700, TimeUnit.MILLISECONDS);

        // -------------- LIMPIEZA AUTOMÁTICA --------------
        emitter.onCompletion(() -> future.cancel(true));
        emitter.onTimeout(() -> future.cancel(true));
        emitter.onError((err) -> future.cancel(true));

        return emitter;
    }

    @Override
    public ResponseEntity<String> createFeature(TestAutomationRequestDTO request) {
        if (request.featureName() == null || request.featureName().trim().isEmpty()) {
            return ResponseEntity.badRequest().body("name vacío o nulo.");
        }

        String fileName = request.featureName().trim();
        if (!fileName.endsWith(".feature")) {
            fileName += ".feature";
        }

        try {
            Files.createDirectories(Paths.get(FEATURES_FOLDER));
            Path featurePath = Paths.get(FEATURES_FOLDER, fileName);
            Files.writeString(featurePath, request.content());

            // scoreboard.putIfAbsent(fileName, createScoreboardEntry(fileName));
            return ResponseEntity.ok("Archivo " + fileName + " creado correctamente.");
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("No se pudo guardar el .feature: " + e.getMessage());
        }
    }

    @Override
    public ResponseEntity<String> updateFeature(TestAutomationRequestDTO request) {
        if (request.featureName() == null || request.featureName().trim().isEmpty()) {
            return ResponseEntity.badRequest().body("name vacío o nulo.");
        }

        String fileName = request.featureName().trim();
        if (!fileName.endsWith(".feature")) {
            fileName += ".feature";
        }

        Path featurePath = Paths.get(FEATURES_FOLDER, fileName);
        if (!Files.exists(featurePath)) {
            return ResponseEntity.notFound().build();
        }

        try {
            Files.writeString(featurePath, request.content());
            return ResponseEntity.ok("Archivo " + fileName + " actualizado correctamente.");
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("No se pudo actualizar el .feature: " + e.getMessage());
        }
    }

    @Override
    public ResponseEntity<TestAutomationResponseDTO> readFeature(String testName) {
        if (!testName.endsWith(".feature")) {
            testName += ".feature";
        }

        Path featurePath = Paths.get(FEATURES_FOLDER, testName);
        if (!Files.exists(featurePath)) {
            return ResponseEntity.notFound().build();
        }

        try {
            List<String> lines = Files.readAllLines(featurePath);
            String featureTitle = "";
            String scenarioTitle = "";
            List<StepDefinitionDTO> steps = new ArrayList<>();

            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.startsWith("Feature:")) {
                    featureTitle = trimmed.substring("Feature:".length()).trim();
                } else if (trimmed.startsWith("Scenario:")) {
                    scenarioTitle = trimmed.substring("Scenario:".length()).trim();
                } else {
                    String[] stepTypes = { "Given ", "When ", "Then ", "And " };
                    for (String type : stepTypes) {
                        if (trimmed.startsWith(type)) {
                            steps.add(new StepDefinitionDTO(type.trim(), trimmed.substring(type.length()).trim()));
                            break;
                        }
                    }
                }
            }

            TestAutomationResponseDTO response = new TestAutomationResponseDTO(
                    null, testName, null, null, null, null, null,
                    null, null, null, null,
                    featureTitle.isEmpty() ? testName : featureTitle,
                    scenarioTitle.isEmpty() ? "Escenario principal" : scenarioTitle,
                    steps, null, null);

            return ResponseEntity.ok(response);
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Sexta parte del servicio de automatizaciones de pruebas
     * Complementa la implementación añadiendo integración con un modelo de IA
     * (OpenAI) para sugerencias
     * de pruebas y la extracción dinámica de definiciones de pasos desde
     * anotaciones de clases de test.
     */

    @Override
    public ResponseEntity<TestAutomationResponseDTO> chatWithAI(TestAutomationRequestDTO request) {
        if (openaiApiKey == null || openaiApiKey.isEmpty()) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new TestAutomationResponseDTO(
                            null, null, null, null, null, null, null,
                            null, null, null, null,
                            null, null, null,
                            Map.of("error", "OpenAI API Key no configurada"),
                            null));
        }

        String stepsContent;
        try {
            stepsContent = Files.exists(STEPS_FILE_PATH) ? Files.readString(STEPS_FILE_PATH)
                    : "WARNING: No se encontró el archivo con definiciones de steps.";
        } catch (IOException e) {
            stepsContent = "WARNING: Error leyendo archivo de steps: " + e.getMessage();
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(openaiApiKey);
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (orgId != null && !orgId.isEmpty()) {
            headers.set("OpenAI-Organization", orgId);
        }

        Map<String, Object> body = new HashMap<>();
        body.put("model", defaultModel);
        body.put("temperature", 0.7);

        List<Map<String, String>> messages = new ArrayList<>();
        String systemPrompt = buildSystemPrompt(stepsContent, request.existingFeature());
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", request.prompt()));
        body.put("messages", messages);

        try {
            ResponseEntity<String> response = restTemplate.postForEntity(
                    "https://api.openai.com/v1/chat/completions",
                    new HttpEntity<>(body, headers),
                    String.class);

            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new RuntimeException("OpenAI error: " + response.getBody());
            }

            JsonNode root = objectMapper.readTree(response.getBody());
            String assistantReply = root.path("choices").path(0).path("message").path("content").asText();

            return ResponseEntity.ok(new TestAutomationResponseDTO(
                    null, null, null, null, null, null, null,
                    null, null, null, null,
                    null, null, null,
                    Map.of("suggestion", assistantReply),
                    null));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new TestAutomationResponseDTO(
                            null, null, null, null, null, null, null,
                            null, null, null, null,
                            null, null, null,
                            Map.of("error", "Error integrando con OpenAI: " + e.getMessage()),
                            null));
        }
    }

    @Override
    public ResponseEntity<List<StepDefinitionDTO>> getStepsFromAnnotations(String type) {
        try {
            String normalizedType = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);

            List<Class<?>> stepClasses = switch (normalizedType) {
                case "API" -> List.of(Class.forName("com.kraken.tests.ApiSteps"));
                case "WEB" -> List.of(Class.forName("com.kraken.tests.WebTest"));
                default -> throw new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Unsupported step type: " + type);
            };

            List<StepDefinitionDTO> steps = new ArrayList<>();

            for (Class<?> clazz : stepClasses) {
                for (Method m : clazz.getDeclaredMethods()) {
                    if (m.isAnnotationPresent(Given.class))
                        steps.add(new StepDefinitionDTO("Given", m.getAnnotation(Given.class).value()));
                    if (m.isAnnotationPresent(When.class))
                        steps.add(new StepDefinitionDTO("When", m.getAnnotation(When.class).value()));
                    if (m.isAnnotationPresent(Then.class))
                        steps.add(new StepDefinitionDTO("Then", m.getAnnotation(Then.class).value()));
                    if (m.isAnnotationPresent(And.class))
                        steps.add(new StepDefinitionDTO("And", m.getAnnotation(And.class).value()));
                }
            }

            steps.sort(
                    Comparator.comparing(StepDefinitionDTO::type)
                            .thenComparing(StepDefinitionDTO::description));
            return ResponseEntity.ok(steps);

        } catch (ClassNotFoundException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(List.of(new StepDefinitionDTO("Error", "Clase de steps no encontrada: " + e.getMessage())));
        }
    }

    /**
     * Última parte del servicio de automatizaciones de pruebas
     * Incluye métodos auxiliares privados y utilidades para la normalización de
     * entornos, validación de configuraciones, construcción de prompts para IA y
     * regeneración de reportes.
     */

    private StepDefinitionDTO toDto(Method m) {
        if (m.isAnnotationPresent(Given.class))
            return new StepDefinitionDTO("Given", m.getAnnotation(Given.class).value());
        if (m.isAnnotationPresent(When.class))
            return new StepDefinitionDTO("When", m.getAnnotation(When.class).value());
        if (m.isAnnotationPresent(Then.class))
            return new StepDefinitionDTO("Then", m.getAnnotation(Then.class).value());
        return new StepDefinitionDTO("And", m.getAnnotation(And.class).value());
    }

    private String normalizeEnvironment(String environmentTest) {
        if (!org.springframework.util.StringUtils.hasText(environmentTest)) {
            return null;
        }
        return environmentTest.trim().toUpperCase(Locale.ROOT);
    }

    private void ensureValidWebEnvironment(String normalizedEnvironment) {
        if (normalizedEnvironment == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "environmentTest is required for WEB executions");
        }
        if (!List.of("CHROME", "FIREFOX").contains(normalizedEnvironment)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "environmentTest must be 'chrome' o 'firefox' para pruebas WEB");
        }
    }

    // Métodos auxiliares privados
    private TestAutomationResponseDTO mapToDTO(TestAutomation testAutomation) {
        return new TestAutomationResponseDTO(
                testAutomation.getId(),
                testAutomation.getName(),
                testAutomation.getTitle(),
                testAutomation.getType() != null ? testAutomation.getType().name() : null,
                testAutomation.getUser() != null ? testAutomation.getUser().getId() : null,
                testAutomation.getLibraryView() != null ? testAutomation.getLibraryView().getId() : null,
                testAutomation.getCreatedAt(),
                testAutomation.getUpdatedAt(),
                testAutomation.getPassed(),
                testAutomation.getFailed(),
                testAutomation.getTotal(),
                null, null, null, null, null);
    }

    /**
     * Variante que usa los contadores EN VIVO (derivados de las filas reales de
     * ejecución). {@code counts} = [total, passed, failed]; si es {@code null}
     * (sin ejecuciones reales), se reportan 0/0/0 para que la lista sea
     * consistente con el histórico.
     */
    private TestAutomationResponseDTO mapToDTO(TestAutomation testAutomation, int[] counts) {
        int total = counts != null ? counts[0] : 0;
        int passed = counts != null ? counts[1] : 0;
        int failed = counts != null ? counts[2] : 0;
        return new TestAutomationResponseDTO(
                testAutomation.getId(),
                testAutomation.getName(),
                testAutomation.getTitle(),
                testAutomation.getType() != null ? testAutomation.getType().name() : null,
                testAutomation.getUser() != null ? testAutomation.getUser().getId() : null,
                testAutomation.getLibraryView() != null ? testAutomation.getLibraryView().getId() : null,
                testAutomation.getCreatedAt(),
                testAutomation.getUpdatedAt(),
                passed,
                failed,
                total,
                null, null, null, null, null);
    }

    private TestAutomationResponseDTO createScoreboardEntry(String testName) {
        return new TestAutomationResponseDTO(
                null, testName, null, null, null, null, null, null,
                0, 0, 0, null, null, null, null, null);
    }

    // private void updateScoreboard(String testName, boolean success) {
    // TestCaseResponseDTO entry = scoreboard.getOrDefault(testName,
    // createScoreboardEntry(testName));
    // if (success) {
    // entry = new TestCaseResponseDTO(
    // entry.id(), entry.name(), entry.title(),
    // entry.userId(), entry.libraryViewId(),
    // entry.createdAt(), entry.updatedAt(),
    // entry.passed() != null ? entry.passed() + 1 : 1,
    // entry.failed(),
    // entry.total() != null ? entry.total() + 1 : 1,
    // entry.featureTitle(), entry.scenarioTitle(),
    // entry.steps(), entry.chatResponse(), entry.logs()
    // );
    // } else {
    // entry = new TestCaseResponseDTO(
    // entry.id(), entry.name(), entry.title(),
    // entry.userId(), entry.libraryViewId(),
    // entry.createdAt(), entry.updatedAt(),
    // entry.passed(),
    // entry.failed() != null ? entry.failed() + 1 : 1,
    // entry.total() != null ? entry.total() + 1 : 1,
    // entry.featureTitle(), entry.scenarioTitle(),
    // entry.steps(), entry.chatResponse(), entry.logs()
    // );
    // }
    // scoreboard.put(testName, entry);
    // }

    private byte[] readNewBytes(Path path, long start, long end) throws IOException {
        try (FileChannel fc = FileChannel.open(path, StandardOpenOption.READ)) {
            fc.position(start);
            ByteBuffer buffer = ByteBuffer.allocate((int) (end - start));
            fc.read(buffer);
            return buffer.array();
        }
    }

    private String buildSystemPrompt(String stepsContent, String existingFeature) {
        String prompt = "Eres un generador de features en formato JSON.\n\n"
                + "Debes usar exclusivamente estos Steps de Cucumber (Java):\n\n"
                + "### CONTENIDO DE WebTest.java ###\n"
                + stepsContent
                + "\n### FIN DEL CONTENIDO ###\n\n"
                + "INSTRUCCIONES:\n"
                + "- Devuelve únicamente JSON con esta estructura:\n"
                + "{\n"
                + "  \"feature\": \"<NombreDelFeature>\",\n"
                + "  \"scenario\": \"<NombreDelScenario>\",\n"
                + "  \"steps\": [\n"
                + "    { \"type\": \"Given\", \"description\": \"...\" },\n"
                + "    { \"type\": \"When\", \"description\": \"...\" },\n"
                + "    { \"type\": \"Then\", \"description\": \"...\" }\n"
                + "  ]\n"
                + "}\n\n"
                + "- Usa guiones_bajos en \"feature\" sin espacios.\n";

        if (existingFeature != null && !existingFeature.isEmpty()) {
            prompt += "\n=== Feature Actual (Contexto) ===\n"
                    + existingFeature
                    + "\n=== Fin del Feature Actual ===\n"
                    + "Ajusta/añade pasos manteniendo la intención previa.\n";
        }

        return prompt;
    }

    public ResponseEntity<Resource> regenerateReportFromExecutionId(String executionId) {
        // TestCaseExecution execution = executionRepository.findById(executionId)
        // .orElseThrow(() -> new ResourceNotFoundException("Execution not found"));

        String report = engineExecutor.regenerateReportFromExecutionId(executionId);
        Path reportPath = Paths.get(report + "/report.html");
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(new FileSystemResource(reportPath.toFile()));
        // return report;
    }

    @Override
    public boolean cancelExecution(String executionId) {
        Optional<TestAutomationExecution> executionOption = executionRepository.findById(executionId);
        if (executionOption.isPresent()) {
            TestAutomationExecution execution = executionOption.get();
            if (!execution.isFinalized()) {
                execution.setStatus(TestAutomationExecution.ExecutionStatus.valueOf("CANCELED"));
                executionRepository.save(execution);
                return true;
            }
        }
        return false;
    }
}
