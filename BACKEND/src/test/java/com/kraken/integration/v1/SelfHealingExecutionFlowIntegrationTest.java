package com.kraken.integration.v1;

import com.kraken.core.engine.selfhealing.SelfHealingLocatorApplyService;
import com.kraken.core.engine.selfhealing.SelfHealingLocatorStagingService;
import com.kraken.core.engine.selfhealing.StagedHealedLocator;
import com.kraken.enums.Permission;
import com.kraken.models.LibraryApplication;
import com.kraken.models.LibraryView;
import com.kraken.models.SelfHealingEvent;
import com.kraken.models.TestAutomation;
import com.kraken.models.TestAutomationExecution;
import com.kraken.repositories.LibraryViewRepository;
import com.kraken.repositories.TestAutomationExecutionRepository;
import com.kraken.repositories.TestAutomationRepository;
import com.kraken.services.v1.SelfHealingAuditLogService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * TST-I-02
 * Integracion Backend ExecutionEngine + SelfHealingEngine para flujo completo exito healing.
 *
 * Se valida el branch de exito en EngineExecutor:
 * 1) SelfHealingLocatorStagingService acumula locators healed durante la ejecucion.
 * 2) SelfHealingAuditLogService persiste eventos HEALED en DB.
 * 3) SelfHealingLocatorApplyService aplica cambios al .feature (persistencia diferida).
 * 4) staging queda limpio tras aplicar, evitando re-aplicar en la misma corrida.
 */
@DisplayName("TST-I-02 - Flujo completo de exito healing")
class SelfHealingExecutionFlowIntegrationTest extends AbstractFeature06IntegrationTest {

    @Autowired
    private SelfHealingLocatorStagingService stagingService;

    @Autowired
    private SelfHealingAuditLogService auditLogService;

    @Autowired
    private SelfHealingLocatorApplyService locatorApplyService;

    @Autowired
    private TestAutomationRepository testAutomationRepository;

    @Autowired
    private TestAutomationExecutionRepository executionRepository;

    @Autowired
    private LibraryViewRepository libraryViewRepository;

    private static final Path FEATURES_DIR = Paths.get("/app", "features");

    private final List<String> executionIdsToCleanup = new ArrayList<>();
    private final List<Path> featureFilesToCleanup = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (String executionId : executionIdsToCleanup) {
            stagingService.clear(executionId);
        }
        executionIdsToCleanup.clear();

        for (Path featurePath : featureFilesToCleanup) {
            try {
                Files.deleteIfExists(featurePath);
            } catch (IOException ignored) {
                // Best effort cleanup for integration resources.
            }
        }
        featureFilesToCleanup.clear();
    }

    @Test
    @DisplayName("Branch success: staging + audit HEALED + apply al feature + clear staging")
    void shouldRunSuccessfulHealingFlowEndToEnd() throws IOException {
        assumeTrue(tryCreateFeaturesDir(), "Skipped: sin permisos de escritura en " + FEATURES_DIR);

        TestActor actor = createActor(Permission.LOGS_INDEX);
        LibraryApplication app = createLibraryApplication(actor);
        ExecutionFixture fixture = createExecutionFixture(actor, app, "TSTI02-Success");

        String executionId = fixture.execution().getId();
        executionIdsToCleanup.add(executionId);

        String originalLocatorValue = "old-login-button";
        String healedLocatorValue = "new-login-button";

        Path featureFile = FEATURES_DIR.resolve(fixture.script().getName() + ".feature");
        featureFilesToCleanup.add(featureFile);
        Files.writeString(featureFile,
                "Feature: Login\n"
                        + "  Scenario: successful healing\n"
                        + "    Then I click " + originalLocatorValue + "\n");

        stagingService.stage(staged(
                executionId,
                fixture.script().getName(),
                "By.id: " + originalLocatorValue,
                "id",
                healedLocatorValue,
                92));

        // Simula branch success de EngineExecutor.executeTestAndReturn(...)
        List<StagedHealedLocator> stagedLocators = stagingService.getStaged(executionId);
        List<SelfHealingEvent> persistedEvents = auditLogService.insertEvents(
                executionId,
                stagedLocators,
                SelfHealingAuditLogService.STATUS_HEALED
        );

        boolean scriptPersisted = locatorApplyService.applyStagedLocators(executionId);
        if (scriptPersisted) {
            auditLogService.publishScriptPersistedEvent(persistedEvents, stagedLocators.size());
        }

        assertTrue(scriptPersisted, "En flujo exitoso debe aplicarse el cambio al script");
        assertFalse(stagingService.hasStaged(executionId), "Staging debe quedar limpio tras apply");

        String updatedContent = Files.readString(featureFile);
        assertTrue(updatedContent.contains(healedLocatorValue), "El locator healed debe persistirse en el .feature");
        assertFalse(updatedContent.contains(originalLocatorValue), "El locator original no debe quedar en el .feature");

        List<SelfHealingEvent> eventsByExecution = auditLogService.findByExecutionId(executionId);
        assertEquals(1, eventsByExecution.size(), "Debe persistir 1 evento HEALED para la ejecucion");
        SelfHealingEvent event = eventsByExecution.get(0);

        assertEquals(SelfHealingAuditLogService.STATUS_HEALED, event.getEventStatus());
        assertEquals(actor.organization().getId(), event.getOrganizationId());
        assertEquals(app.getId(), event.getApplicationId());
        assertEquals(fixture.script().getId(), event.getScriptId());
        assertEquals(fixture.script().getName(), event.getScriptName());
        assertEquals("By.id: " + originalLocatorValue, event.getLocatorOld());
        assertEquals("id:" + healedLocatorValue, event.getLocatorNew());
        assertNotNull(event.getCreatedAt());
    }

    @Test
    @DisplayName("Despues de apply exitoso, una segunda aplicacion sin staging retorna false")
    void shouldBeIdempotentAfterSuccessfulApply() throws IOException {
        assumeTrue(tryCreateFeaturesDir(), "Skipped: sin permisos de escritura en " + FEATURES_DIR);

        TestActor actor = createActor(Permission.LOGS_INDEX);
        LibraryApplication app = createLibraryApplication(actor);
        ExecutionFixture fixture = createExecutionFixture(actor, app, "TSTI02-Idempotent");

        String executionId = fixture.execution().getId();
        executionIdsToCleanup.add(executionId);

        Path featureFile = FEATURES_DIR.resolve(fixture.script().getName() + ".feature");
        featureFilesToCleanup.add(featureFile);
        Files.writeString(featureFile, "Feature: Idempotent\n  Then value old-id\n");

        stagingService.stage(staged(
                executionId,
                fixture.script().getName(),
                "By.id: old-id",
                "id",
                "new-id",
                83));

        List<StagedHealedLocator> firstBatch = stagingService.getStaged(executionId);
        auditLogService.insertEvents(executionId, firstBatch, SelfHealingAuditLogService.STATUS_HEALED);
        boolean firstApply = locatorApplyService.applyStagedLocators(executionId);
        boolean secondApply = locatorApplyService.applyStagedLocators(executionId);

        assertTrue(firstApply, "La primera aplicacion debe persistir cambios");
        assertFalse(secondApply, "Sin staging remanente, la segunda aplicacion debe retornar false");
    }

    private ExecutionFixture createExecutionFixture(TestActor actor,
                                                    LibraryApplication application,
                                                    String scriptPrefix) {
        LibraryView view = libraryViewRepository.save(LibraryView.builder()
                .name("View-" + UUID.randomUUID())
                .libraryApplication(application)
                .build());

        TestAutomation script = testAutomationRepository.save(TestAutomation.builder()
                .name(scriptPrefix + "-" + UUID.randomUUID())
                .title("Title " + scriptPrefix)
                .user(actor.user())
                .userUpd(actor.user())
                .type(TestAutomation.TestAutomationType.WEB)
                .libraryView(view)
                .libraryApplication(application)
                .build());

        TestAutomationExecution execution = executionRepository.save(TestAutomationExecution.builder()
                .status(TestAutomationExecution.ExecutionStatus.RUNNING)
                .comment("integration self-healing success flow")
                .createdBy(actor.user().getId())
                .testAutomation(script)
                .environmentTest("LOCAL")
                .build());

        return new ExecutionFixture(application, script, execution);
    }

    private StagedHealedLocator staged(String executionId,
                                       String scriptName,
                                       String originalLocator,
                                       String healedType,
                                       String healedValue,
                                       int score) {
        return StagedHealedLocator.builder()
                .executionId(executionId)
                .testAutomationName(scriptName)
                .originalLocator(originalLocator)
                .healedLocatorType(healedType)
                .healedLocatorValue(healedValue)
                .scoreConfianza(score)
                .source("AI")
                .strategy("HEALENIUM")
                .stagedAt(LocalDateTime.now())
                .build();
    }

    private boolean tryCreateFeaturesDir() {
        try {
            Files.createDirectories(FEATURES_DIR);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private record ExecutionFixture(LibraryApplication application,
                                    TestAutomation script,
                                    TestAutomationExecution execution) {
    }
}