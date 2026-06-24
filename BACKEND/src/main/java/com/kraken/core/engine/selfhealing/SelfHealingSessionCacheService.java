package com.kraken.core.engine.selfhealing;

import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class SelfHealingSessionCacheService {

    private final ConcurrentMap<String, Set<String>> healedStepsByExecution = new ConcurrentHashMap<>();

    public boolean isAlreadyHealed(String executionId, String stepKey) {
        if (isBlank(executionId) || isBlank(stepKey)) {
            return false;
        }
        return Optional.ofNullable(healedStepsByExecution.get(executionId))
                .map(steps -> steps.contains(normalize(stepKey)))
                .orElse(false);
    }

    public void markHealed(String executionId, String stepKey) {
        if (isBlank(executionId) || isBlank(stepKey)) {
            return;
        }

        healedStepsByExecution.compute(executionId, (id, existing) -> {
            Set<String> steps = existing == null ? ConcurrentHashMap.newKeySet() : existing;
            steps.add(normalize(stepKey));
            return steps;
        });
    }

    public Set<String> getHealedSteps(String executionId) {
        if (isBlank(executionId)) {
            return Collections.emptySet();
        }

        Set<String> steps = healedStepsByExecution.get(executionId);
        if (steps == null) {
            return Collections.emptySet();
        }

        return Collections.unmodifiableSet(new LinkedHashSet<>(steps));
    }

    public void clearSession(String executionId) {
        if (isBlank(executionId)) {
            return;
        }
        healedStepsByExecution.remove(executionId);
    }

    private String normalize(String value) {
        return value.trim().toLowerCase();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
