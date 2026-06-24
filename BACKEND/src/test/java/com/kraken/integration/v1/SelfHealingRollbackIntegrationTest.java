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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * TST-I-03
 * Integracion Backend para flujo healing parcial + fallo posterior + persistencia.
 *
 * Se valida el branch de fallo en EngineExecutor:
 * 1) Durante la corrida pueden existir locators healed en staging.
 * 2) Si el resultado final de la ejecucion es FAIL, se persisten eventos FAILED.
 * 3) Los locators healed deben persistirse igualmente en el .feature.
 */
@DisplayName("TST-I-03 - Flujo de persistencia en fallo posterior")
class SelfHealingRollbackIntegrationTest extends AbstractFeature06IntegrationTest {

    @Autowired
    private SelfHealingLocatorStagingService stagingService;

    @Autowired
    private SelfHealingLocatorApplyService locatorApplyService;

    @Autowired
    private SelfHealingAuditLogService auditLogService;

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
    @DisplayName("En fallo final: persiste FAILED, limpia staging y sí modifica el feature con los locators reparados")
    void shouldPersistStagedChangesWhenExecutionFails() throws IOException {
        assumeTrue(tryCreateFeaturesDir(), "Skipped: sin permisos de escritura en " + FEATURES_DIR);

        TestActor actor = createActor(Permission.LOGS_INDEX);
        LibraryApplication app = createLibraryApplication(actor);
        ExecutionFixture fixture = createExecutionFixture(actor, app, "TSTI03-Rollback");

        String executionId = fixture.execution().getId();
        executionIdsToCleanup.add(executionId);

        String originalLocatorValue = "old-submit-btn";
        String healedLocatorValue = "new-submit-btn";

        Path featureFile = FEATURES_DIR.resolve(fixture.script().getName() + ".feature");
        featureFilesToCleanup.add(featureFile);

        String originalFeatureContent = "Feature: Rollback\n"
                + "  Scenario: fail after healing\n"
                + "    Then I click " + originalLocatorValue + "\n";
        Files.writeString(featureFile, originalFeatureContent);

        // Simula healing exitoso en un paso intermedio (queda staged, aun no aplicado al script)
        stagingService.stage(staged(
                executionId,
                fixture.script().getName(),
                "By.id: " + originalLocatorValue,
                "id",
                healedLocatorValue,
                85));

        // Simula fallo posterior en la misma ejecución: branch FAIL de EngineExecutor
        List<StagedHealedLocator> stagedLocators = stagingService.getStaged(executionId);
        List<SelfHealingEvent> failedEvents = auditLogService.insertEvents(
                executionId,
                stagedLocators,
                SelfHealingAuditLogService.STATUS_FAILED
        );
        boolean scriptPersisted = locatorApplyService.applyStagedLocators(executionId);

        assertEquals(1, failedEvents.size(), "Debe persistir 1 evento FAILED para el locator staged");
        assertEquals(SelfHealingAuditLogService.STATUS_FAILED, failedEvents.get(0).getEventStatus());
        assertTrue(scriptPersisted,
            "Las correcciones healed deben persistirse en el script aunque la ejecución falle");

        assertFalse(stagingService.hasStaged(executionId),
            "Tras aplicar los cambios, el staging debe quedar limpio");

        String contentAfterFailure = Files.readString(featureFile);
        assertFalse(contentAfterFailure.equals(originalFeatureContent),
            "El archivo .feature debe reflejar los locators healed aunque la ejecución falle");
        assertFalse(contentAfterFailure.contains(originalLocatorValue));
        assertTrue(contentAfterFailure.contains(healedLocatorValue));

        List<SelfHealingEvent> eventsByExecution = auditLogService.findByExecutionId(executionId);
        assertEquals(1, eventsByExecution.size());
        assertEquals(SelfHealingAuditLogService.STATUS_FAILED, eventsByExecution.get(0).getEventStatus());
        assertEquals(actor.organization().getId(), eventsByExecution.get(0).getOrganizationId());
    }

    @Test
        @DisplayName("Aplicar cambios en una ejecución fallida solo limpia su propio staging")
        void shouldApplyOnlyFailedExecutionStaging() {
        TestActor actor = createActor(Permission.LOGS_INDEX);
        LibraryApplication app = createLibraryApplication(actor);

        ExecutionFixture failedFixture = createExecutionFixture(actor, app, "TSTI03-Failed");
        ExecutionFixture otherFixture = createExecutionFixture(actor, app, "TSTI03-Other");

        String failedExecId = failedFixture.execution().getId();
        String otherExecId = otherFixture.execution().getId();
        executionIdsToCleanup.add(failedExecId);
        executionIdsToCleanup.add(otherExecId);

        stagingService.stage(staged(failedExecId, failedFixture.script().getName(), "By.id: a", "id", "a2", 70));
        stagingService.stage(staged(otherExecId, otherFixture.script().getName(), "By.id: b", "id", "b2", 71));

        // Persistencia de la ejecución fallida
        List<StagedHealedLocator> failedStaged = stagingService.getStaged(failedExecId);
        auditLogService.insertEvents(failedExecId, failedStaged, SelfHealingAuditLogService.STATUS_FAILED);
        boolean failedScriptPersisted = locatorApplyService.applyStagedLocators(failedExecId);

        assertTrue(failedScriptPersisted,
            "La ejecución fallida debe persistir sus locators healed si ya fueron encontrados");
        assertFalse(stagingService.hasStaged(failedExecId),
            "La ejecución fallida debe quedar sin staged tras aplicar cambios");
        assertTrue(stagingService.hasStaged(otherExecId),
            "Persistir una ejecución no debe borrar staged de otras ejecuciones");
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
                .comment("integration self-healing rollback flow")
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
