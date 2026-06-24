package com.kraken.integration.v1;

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
import com.kraken.services.v1.SelfHealingDomainEventPublisher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.matching;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;

/**
 * TST-I-04
 * Integracion Backend + n8n webhook para intake y validacion de eventos.
 *
 * Valida BE-22:
 * - healing_applied para eventos exitosos
 * - healing_failed para eventos fallidos
 * - script_persisted cuando se confirma la persistencia en script
 */
@DisplayName("TST-I-04 - Integracion con webhook n8n")
class SelfHealingWebhookIntegrationTest extends AbstractFeature06IntegrationTest {

    @Autowired
    private SelfHealingAuditLogService selfHealingAuditLogService;

    @Autowired
    private SelfHealingDomainEventPublisher selfHealingDomainEventPublisher;

    @Autowired
    private TestAutomationRepository testAutomationRepository;

    @Autowired
    private TestAutomationExecutionRepository executionRepository;

    @Autowired
    private LibraryViewRepository libraryViewRepository;

    private static final String WEBHOOK_PATH = "/n8n/self-healing";
    private static final String API_KEY = "n8n-test-key";

    @Test
    @DisplayName("Publica healing_applied y script_persisted al webhook n8n con payload valido")
    void shouldPublishAppliedAndScriptPersistedEventsToWebhook() {
        configurePublisherForWebhook();
        stubWebhookEndpoint(202);

        TestActor actor = createActor(Permission.LOGS_INDEX);
        ExecutionFixture fixture = createExecutionFixture(actor, createLibraryApplication(actor), "TSTI04-Applied");

        List<StagedHealedLocator> stagedLocators = List.of(
                staged(fixture.execution().getId(), fixture.script().getName(), "By.id: login-btn", "id", "login-btn-v2", 86),
                staged(fixture.execution().getId(), fixture.script().getName(), "By.css: .submit", "css", ".submit-v2", 80)
        );

        List<SelfHealingEvent> persistedEvents = selfHealingAuditLogService.insertEvents(
                fixture.execution().getId(),
                stagedLocators,
                SelfHealingAuditLogService.STATUS_HEALED
        );
        selfHealingAuditLogService.publishScriptPersistedEvent(persistedEvents, stagedLocators.size());

        // 2 healing_applied + 1 script_persisted
        WIRE_MOCK.verify(exactly(3),
                postRequestedFor(urlEqualTo(WEBHOOK_PATH))
                        .withHeader("X-API-KEY", equalTo(API_KEY))
                        .withHeader("Authorization", matching("Bearer\\s+" + API_KEY)));

        WIRE_MOCK.verify(exactly(2),
                postRequestedFor(urlEqualTo(WEBHOOK_PATH))
                        .withRequestBody(matching(".*\"event_name\"\\s*:\\s*\"healing_applied\".*"))
                        .withRequestBody(matching(".*\"event_status\"\\s*:\\s*\"HEALED\".*"))
                        .withRequestBody(matching(".*\"execution_id\"\\s*:\\s*\"" + fixture.execution().getId() + "\".*")));

        WIRE_MOCK.verify(exactly(1),
                postRequestedFor(urlEqualTo(WEBHOOK_PATH))
                        .withRequestBody(matching(".*\"event_name\"\\s*:\\s*\"script_persisted\".*"))
                        .withRequestBody(matching(".*\"persisted_locators_count\"\\s*:\\s*2.*"))
                        .withRequestBody(matching(".*\"script_id\"\\s*:\\s*\"" + fixture.script().getId() + "\".*")));
    }

    @Test
    @DisplayName("Publica healing_failed al webhook n8n cuando el estado del evento es FAILED")
    void shouldPublishFailedEventsToWebhook() {
        configurePublisherForWebhook();
        stubWebhookEndpoint(200);

        TestActor actor = createActor(Permission.LOGS_INDEX);
        ExecutionFixture fixture = createExecutionFixture(actor, createLibraryApplication(actor), "TSTI04-Failed");

        selfHealingAuditLogService.insertEvents(
                fixture.execution().getId(),
                List.of(staged(
                        fixture.execution().getId(),
                        fixture.script().getName(),
                        "By.id: old-broken",
                        "id",
                        "new-broken",
                        64)),
                SelfHealingAuditLogService.STATUS_FAILED
        );

        WIRE_MOCK.verify(exactly(1),
                postRequestedFor(urlEqualTo(WEBHOOK_PATH))
                        .withHeader("X-API-KEY", equalTo(API_KEY))
                        .withRequestBody(matching(".*\"event_name\"\\s*:\\s*\"healing_failed\".*"))
                        .withRequestBody(matching(".*\"event_status\"\\s*:\\s*\"FAILED\".*"))
                        .withRequestBody(matching(".*\"organization_id\"\\s*:\\s*\"" + actor.organization().getId() + "\".*")));
    }

    private void configurePublisherForWebhook() {
        ReflectionTestUtils.setField(selfHealingDomainEventPublisher, "eventsEnabled", true);
        ReflectionTestUtils.setField(selfHealingDomainEventPublisher, "eventsEndpoint", providerBaseUrl() + WEBHOOK_PATH);
        ReflectionTestUtils.setField(selfHealingDomainEventPublisher, "eventsApiKey", API_KEY);
        ReflectionTestUtils.setField(selfHealingDomainEventPublisher, "eventsApiKeyHeaderName", "X-API-KEY");
    }

    private void stubWebhookEndpoint(int statusCode) {
        WIRE_MOCK.stubFor(post(urlPathEqualTo(WEBHOOK_PATH))
                .willReturn(aResponse().withStatus(statusCode)));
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
                .comment("integration self-healing webhook flow")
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
