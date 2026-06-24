package com.kraken.core.engine.selfhealing;

import com.kraken.dto.responses.v1.SelfHealingResultDTO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class SelfHealingPauseService {

    private final ConcurrentMap<String, SelfHealingPauseContext> pausesByExecutionId = new ConcurrentHashMap<>();

    public SelfHealingPauseContext pause(String executionId,
                                         String testAutomationId,
                                         String reason,
                                         SelfHealingResultDTO pendingSelection) {
        SelfHealingPauseContext context = SelfHealingPauseContext.builder()
                .executionId(executionId)
                .testAutomationId(testAutomationId)
                .reason(reason)
                .pendingSelection(pendingSelection)
                .pausedAt(LocalDateTime.now())
                .resolved(false)
                .build();

        pausesByExecutionId.put(executionId, context);
        return context;
    }

    public Optional<SelfHealingPauseContext> getPause(String executionId) {
        return Optional.ofNullable(pausesByExecutionId.get(executionId));
    }

    public boolean isPaused(String executionId) {
        SelfHealingPauseContext context = pausesByExecutionId.get(executionId);
        return context != null && !context.isResolved();
    }

    public Optional<SelfHealingPauseContext> resolve(String executionId) {
        SelfHealingPauseContext context = pausesByExecutionId.get(executionId);
        if (context == null) {
            return Optional.empty();
        }

        context.setResolved(true);
        pausesByExecutionId.remove(executionId);
        return Optional.of(context);
    }
}
