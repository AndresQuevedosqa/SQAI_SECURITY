package com.kraken.services.v1;

import com.kraken.core.engine.selfhealing.SelfHealingEvidenceSanitizer;
import com.kraken.core.engine.selfhealing.StagedHealedLocator;
import com.kraken.dto.responses.v1.SelfHealingAuditItemResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.LibraryApplication;
import com.kraken.models.SelfHealingEvent;
import com.kraken.models.TestAutomation;
import com.kraken.models.TestAutomationExecution;
import com.kraken.repositories.SelfHealingEventRepository;
import com.kraken.repositories.TestAutomationExecutionRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SelfHealingAuditLogService {

    private static final Logger log = LoggerFactory.getLogger(SelfHealingAuditLogService.class);

    public static final String STATUS_HEALED = "HEALED";
    public static final String STATUS_WARNING = "WARNING";
    public static final String STATUS_FAILED = "FAILED";

    private final SelfHealingEventRepository selfHealingEventRepository;
    private final TestAutomationExecutionRepository testAutomationExecutionRepository;
    private final SelfHealingEvidenceSanitizer selfHealingEvidenceSanitizer;
    private final SelfHealingDomainEventPublisher selfHealingDomainEventPublisher;

    @Transactional
    public List<SelfHealingEvent> insertEvents(String executionId,
                                               List<StagedHealedLocator> stagedLocators,
                                               String eventStatus) {
        if (stagedLocators == null || stagedLocators.isEmpty()) {
            return List.of();
        }

        TestAutomationExecution execution = testAutomationExecutionRepository.findDetailedById(executionId)
                .orElseThrow(() -> new ResourceNotFoundException("TestAutomationExecution", "id", executionId));

        TestAutomation script = execution.getTestAutomation();
        if (script == null) {
            throw new ResourceNotFoundException("TestAutomation not found for execution");
        }

        LibraryApplication application = script.getLibraryApplication();
        if (application == null) {
            throw new ResourceNotFoundException("LibraryApplication not found for execution");
        }

        List<SelfHealingEvent> eventsToPersist = new ArrayList<>();
        for (StagedHealedLocator stagedLocator : stagedLocators) {
            if (stagedLocator == null) {
                continue;
            }

            eventsToPersist.add(SelfHealingEvent.builder()
                    .executionId(execution.getId())
                    .scriptId(script.getId())
                    .scriptName(resolveScriptName(script, stagedLocator))
                    .locatorOld(selfHealingEvidenceSanitizer.sanitizeLocator(stagedLocator.getOriginalLocator()))
                    .locatorNew(selfHealingEvidenceSanitizer.sanitizeLocator(buildPersistedLocator(stagedLocator)))
                    .score(stagedLocator.getScoreConfianza())
                    .strategy(stagedLocator.getStrategy())
                    .source(stagedLocator.getSource())
                    .eventStatus(normalizeEventStatus(eventStatus))
                    .organizationId(application.getOrganizationId())
                    .applicationId(application.getId())
                    .userId(execution.getCreatedBy())
                    .build());
        }

        if (eventsToPersist.isEmpty()) {
            return List.of();
        }

        log.info("[SelfHealing] About to save {} events for executionId={} (scriptId={})", eventsToPersist.size(), executionId, script != null ? script.getId() : null);
        for (SelfHealingEvent event : eventsToPersist) {
            log.debug("[SelfHealing] Event to persist: executionId={}, scriptId={}, locatorOld={}, locatorNew={}, score={}, strategy={}, organizationId={}, applicationId={}, userId={}",
                    event.getExecutionId(), event.getScriptId(), event.getLocatorOld(), event.getLocatorNew(), event.getScore(), event.getStrategy(), event.getOrganizationId(), event.getApplicationId(), event.getUserId());
        }

        List<SelfHealingEvent> persistedEvents = selfHealingEventRepository.saveAll(eventsToPersist);

        log.info("[SelfHealing] Successfully saved {} events for executionId={}", persistedEvents.size(), executionId);
        for (SelfHealingEvent event : persistedEvents) {
            log.debug("[SelfHealing] Persisted event: id={}, executionId={}, scriptId={}, locatorOld={}, locatorNew={}, score={}, strategy={}, organizationId={}, applicationId={}, userId={}",
                    event.getId(), event.getExecutionId(), event.getScriptId(), event.getLocatorOld(), event.getLocatorNew(), event.getScore(), event.getStrategy(), event.getOrganizationId(), event.getApplicationId(), event.getUserId());
        }

        for (SelfHealingEvent event : persistedEvents) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("event_id", event.getId());
            payload.put("execution_id", event.getExecutionId());
            payload.put("script_id", event.getScriptId());
            payload.put("script_name", event.getScriptName());
            payload.put("organization_id", event.getOrganizationId());
            payload.put("application_id", event.getApplicationId());
            payload.put("user_id", event.getUserId());
            payload.put("source", event.getSource());
            payload.put("strategy", event.getStrategy());
            payload.put("score", event.getScore());
            payload.put("event_status", event.getEventStatus());
            payload.put("locator_old", event.getLocatorOld());
            payload.put("locator_new", event.getLocatorNew());

            String domainEventName = STATUS_FAILED.equalsIgnoreCase(event.getEventStatus())
                    ? "healing_failed"
                    : "healing_applied";
            selfHealingDomainEventPublisher.publish(domainEventName, payload);
        }

        return persistedEvents;
    }

    public void publishScriptPersistedEvent(List<SelfHealingEvent> persistedEvents, int persistedLocatorsCount) {
        if (persistedEvents == null || persistedEvents.isEmpty()) {
            return;
        }

        SelfHealingEvent firstEvent = persistedEvents.get(0);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("execution_id", firstEvent.getExecutionId());
        payload.put("script_id", firstEvent.getScriptId());
        payload.put("script_name", firstEvent.getScriptName());
        payload.put("organization_id", firstEvent.getOrganizationId());
        payload.put("application_id", firstEvent.getApplicationId());
        payload.put("user_id", firstEvent.getUserId());
        payload.put("persisted_locators_count", persistedLocatorsCount);

        selfHealingDomainEventPublisher.publish("script_persisted", payload);
    }

    @Transactional(readOnly = true)
    public List<SelfHealingEvent> findByExecutionId(String executionId) {
        return selfHealingEventRepository.findByExecutionIdOrderByCreatedAtAsc(executionId);
    }

    @Transactional(readOnly = true)
    public List<SelfHealingEvent> findByExecutionIdAndOrganizationId(String executionId, String organizationId) {
        return selfHealingEventRepository.findByExecutionIdAndOrganizationIdOrderByCreatedAtAsc(executionId, organizationId);
    }

    @Transactional(readOnly = true)
    public Page<SelfHealingEvent> findByOrganizationId(String organizationId, Pageable pageable) {
        return selfHealingEventRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId, pageable);
    }

    @Transactional(readOnly = true)
    public List<String> findExecutionIdsWithEvents(List<String> executionIds) {
        if (executionIds == null || executionIds.isEmpty()) {
            return List.of();
        }
        return selfHealingEventRepository.findExecutionIdsWithEvents(executionIds);
    }

    @Transactional(readOnly = true)
    public Page<SelfHealingAuditItemResponseDTO> findAuditByOrganization(String organizationId,
                                                                          int page,
                                                                          int size,
                                                                          LocalDate fromDate,
                                                                          LocalDate toDate,
                                                                          String userId,
                                                                          String script,
                                                                          String status) {
        int safeSize = Math.min(size > 0 ? size : 30, 100);
        Pageable pageable = org.springframework.data.domain.PageRequest.of(
                Math.max(page, 0),
                safeSize,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));

        LocalDateTime fromDateTime = fromDate == null ? null : fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate == null ? null : toDate.plusDays(1).atStartOfDay();

        Page<SelfHealingEvent> events = selfHealingEventRepository.findAuditByOrganizationWithFilters(
                organizationId,
                fromDateTime,
                toDateTimeExclusive,
                normalizeFilter(userId),
                normalizeFilter(script),
                normalizeStatus(status),
                pageable);

        return events.map(this::mapAuditItem);
    }

    private String resolveScriptName(TestAutomation script, StagedHealedLocator stagedLocator) {
        if (stagedLocator.getTestAutomationName() != null && !stagedLocator.getTestAutomationName().isBlank()) {
            return stagedLocator.getTestAutomationName();
        }
        return script.getName();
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

        return switch (locatorType.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "id" -> "id:" + locatorValue;
            case "name" -> "name:" + locatorValue;
            case "css", "cssselector" -> locatorValue;
            case "xpath" -> locatorValue;
            default -> locatorValue;
        };
    }

    private String normalizeEventStatus(String eventStatus) {
        if (eventStatus == null || eventStatus.isBlank()) {
            return STATUS_HEALED;
        }
        return eventStatus.trim().toUpperCase();
    }

    private String normalizeFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        return status.trim().toUpperCase();
    }

    private SelfHealingAuditItemResponseDTO mapAuditItem(SelfHealingEvent event) {
        return new SelfHealingAuditItemResponseDTO(
                event.getId(),
                event.getExecutionId(),
                event.getScriptId(),
                event.getScriptName(),
                event.getLocatorOld(),
                event.getLocatorNew(),
                event.getScore(),
                event.getStrategy(),
                event.getSource(),
                event.getEventStatus(),
                event.getOrganizationId(),
                event.getApplicationId(),
                event.getUserId(),
                event.getCreatedAt());
    }
}