package com.kraken.integration.v1;

import com.kraken.core.engine.selfhealing.StagedHealedLocator;
import com.kraken.enums.Permission;
import com.kraken.models.LibraryApplication;
import com.kraken.models.LibraryView;
import com.kraken.models.SelfHealingEvent;
import com.kraken.models.TestAutomation;
import com.kraken.models.TestAutomationExecution;
import com.kraken.repositories.LibraryViewRepository;
import com.kraken.repositories.SelfHealingEventRepository;
import com.kraken.repositories.TestAutomationExecutionRepository;
import com.kraken.repositories.TestAutomationRepository;
import com.kraken.services.v1.SelfHealingAuditLogService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TST-I-01
 * Integracion Backend + DB: alta de eventos self_healing_event y consulta historica por org.
 *
 * Traza: BDD-11; RN-24, RN-25, RN-26; SEC-01, SEC-07
 */
@DisplayName("TST-I-01 - Integracion SelfHealingAuditLog + DB")
class SelfHealingAuditLogIntegrationTest extends AbstractFeature06IntegrationTest {

    @Autowired
    private SelfHealingAuditLogService selfHealingAuditLogService;

    @Autowired
    private SelfHealingEventRepository selfHealingEventRepository;

    @Autowired
    private TestAutomationRepository testAutomationRepository;

    @Autowired
    private TestAutomationExecutionRepository testAutomationExecutionRepository;

    @Autowired
    private LibraryViewRepository libraryViewRepository;

    @Test
    @DisplayName("Inserta eventos self_healing_event y los consulta por executionId en orden ascendente")
    void shouldInsertAndFetchEventsByExecutionId() {
        TestActor actor = createActor(Permission.LOGS_INDEX);
        String orgId = actor.organization().getId();

        ExecutionFixture fixture = createExecutionFixture(actor, createLibraryApplication(actor), "Script-I01-A");
        String executionId = fixture.execution().getId();

        List<StagedHealedLocator> staged = List.of(
                staged(executionId, fixture.script().getName(), "By.id: login-btn", "id", "login-btn-v2", 88),
                staged(executionId, fixture.script().getName(), "By.css: .submit", "css", ".submit-v2", 81)
        );

        List<SelfHealingEvent> persisted = selfHealingAuditLogService.insertEvents(
                executionId,
                staged,
                SelfHealingAuditLogService.STATUS_HEALED
        );

        assertEquals(2, persisted.size(), "Debe persistir 2 eventos en self_healing_event");
        assertTrue(persisted.stream().allMatch(e -> orgId.equals(e.getOrganizationId())));
        assertTrue(persisted.stream().allMatch(e -> SelfHealingAuditLogService.STATUS_HEALED.equals(e.getEventStatus())));

        List<SelfHealingEvent> byExecution = selfHealingAuditLogService.findByExecutionId(executionId);
        assertEquals(2, byExecution.size(), "Debe recuperar 2 eventos por executionId");

        SelfHealingEvent first = byExecution.get(0);
        SelfHealingEvent second = byExecution.get(1);
        assertNotNull(first.getCreatedAt());
        assertNotNull(second.getCreatedAt());
        assertTrue(!first.getCreatedAt().isAfter(second.getCreatedAt()),
                "findByExecutionIdOrderByCreatedAtAsc debe regresar en orden ascendente");

        assertEquals(orgId, first.getOrganizationId());
        assertEquals(fixture.application().getId(), first.getApplicationId());
        assertEquals(fixture.execution().getCreatedBy(), first.getUserId());
    }

    @Test
    @DisplayName("Consulta historica por organizacion filtra correctamente y ordena por fecha descendente")
    void shouldReturnHistoricalEventsOnlyForRequestedOrganization() throws InterruptedException {
        TestActor actorOrgA = createActor(Permission.LOGS_INDEX);
        TestActor actorOrgB = createActor(Permission.LOGS_INDEX);

        ExecutionFixture fixtureA = createExecutionFixture(actorOrgA, createLibraryApplication(actorOrgA), "Script-I01-OrgA");
        ExecutionFixture fixtureB = createExecutionFixture(actorOrgB, createLibraryApplication(actorOrgB), "Script-I01-OrgB");

        selfHealingAuditLogService.insertEvents(
                fixtureA.execution().getId(),
                List.of(staged(
                        fixtureA.execution().getId(),
                        fixtureA.script().getName(),
                        "By.id: first-a",
                        "id",
                        "first-a-v2",
                        72)),
                SelfHealingAuditLogService.STATUS_HEALED
        );

        Thread.sleep(1100); // TIMESTAMP column has 1-second precision; need >1s gap for deterministic DESC order

        selfHealingAuditLogService.insertEvents(
                fixtureA.execution().getId(),
                List.of(staged(
                        fixtureA.execution().getId(),
                        fixtureA.script().getName(),
                        "By.id: second-a",
                        "id",
                        "second-a-v2",
                        79)),
                SelfHealingAuditLogService.STATUS_WARNING
        );

        selfHealingAuditLogService.insertEvents(
                fixtureB.execution().getId(),
                List.of(staged(
                        fixtureB.execution().getId(),
                        fixtureB.script().getName(),
                        "By.id: only-b",
                        "id",
                        "only-b-v2",
                        90)),
                SelfHealingAuditLogService.STATUS_FAILED
        );

        Page<SelfHealingEvent> orgAHistory = selfHealingAuditLogService.findByOrganizationId(
                actorOrgA.organization().getId(),
                PageRequest.of(0, 10)
        );

        assertEquals(2, orgAHistory.getTotalElements(),
                "Solo deben aparecer eventos de la organizacion solicitada");
        assertTrue(orgAHistory.getContent().stream()
                        .allMatch(e -> actorOrgA.organization().getId().equals(e.getOrganizationId())),
                "No deben filtrarse eventos de otras organizaciones");

        List<SelfHealingEvent> content = orgAHistory.getContent();
        assertEquals(SelfHealingAuditLogService.STATUS_WARNING, content.get(0).getEventStatus(),
                "El evento mas reciente debe ir primero (desc)");
        assertEquals(SelfHealingAuditLogService.STATUS_HEALED, content.get(1).getEventStatus(),
                "El evento mas antiguo debe ir despues");
    }

    @Test
    @DisplayName("findByExecutionIdAndOrganizationId retorna vacio cuando execution existe pero org no coincide")
    void shouldReturnEmptyWhenExecutionBelongsToDifferentOrganization() {
        TestActor actorOrgA = createActor(Permission.LOGS_INDEX);
        TestActor actorOrgB = createActor(Permission.LOGS_INDEX);

        ExecutionFixture fixtureA = createExecutionFixture(actorOrgA, createLibraryApplication(actorOrgA), "Script-I01-Filter");

        selfHealingAuditLogService.insertEvents(
                fixtureA.execution().getId(),
                List.of(staged(
                        fixtureA.execution().getId(),
                        fixtureA.script().getName(),
                        "By.id: x",
                        "id",
                        "x2",
                        65)),
                SelfHealingAuditLogService.STATUS_HEALED
        );

        List<SelfHealingEvent> wrongOrgResult = selfHealingAuditLogService.findByExecutionIdAndOrganizationId(
                fixtureA.execution().getId(),
                actorOrgB.organization().getId()
        );

        assertTrue(wrongOrgResult.isEmpty(),
                "No debe retornar eventos si el executionId pertenece a otra organizacion");
    }

    @Test
    @DisplayName("insertEvents no persiste cuando stagedLocators esta vacio")
    void shouldNotPersistWhenStagedLocatorsIsEmpty() {
        TestActor actor = createActor(Permission.LOGS_INDEX);
        ExecutionFixture fixture = createExecutionFixture(actor, createLibraryApplication(actor), "Script-I01-Empty");

        long before = selfHealingEventRepository.count();
        List<SelfHealingEvent> result = selfHealingAuditLogService.insertEvents(
                fixture.execution().getId(),
                List.of(),
                SelfHealingAuditLogService.STATUS_HEALED
        );
        long after = selfHealingEventRepository.count();

        assertTrue(result.isEmpty(), "Con staged vacio debe retornar lista vacia");
        assertEquals(before, after, "No debe crear registros en DB con staged vacio");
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

        TestAutomationExecution execution = testAutomationExecutionRepository.save(TestAutomationExecution.builder()
                .status(TestAutomationExecution.ExecutionStatus.RUNNING)
                .comment("integration test")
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

    private record ExecutionFixture(LibraryApplication application,
                                    TestAutomation script,
                                    TestAutomationExecution execution) {
    }
}
