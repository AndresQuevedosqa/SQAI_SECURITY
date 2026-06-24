package com.kraken.core.engine.selfhealing;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class SelfHealingLocatorStagingService {

    private static final ConcurrentMap<String, List<StagedHealedLocator>> STAGED_BY_EXECUTION = new ConcurrentHashMap<>();

    public void stage(StagedHealedLocator stagedHealedLocator) {
        if (stagedHealedLocator == null || isBlank(stagedHealedLocator.getExecutionId())) {
            return;
        }

        STAGED_BY_EXECUTION.compute(stagedHealedLocator.getExecutionId(), (executionId, existing) -> {
            List<StagedHealedLocator> staged = existing == null ? Collections.synchronizedList(new ArrayList<>()) : existing;
            synchronized (staged) {
                int existingIndex = findExistingIndex(staged, stagedHealedLocator);
                if (existingIndex >= 0) {
                    StagedHealedLocator current = staged.get(existingIndex);
                    if (shouldReplace(current, stagedHealedLocator)) {
                        staged.set(existingIndex, stagedHealedLocator);
                    }
                } else {
                    staged.add(stagedHealedLocator);
                }
            }
            return staged;
        });
    }

    private int findExistingIndex(List<StagedHealedLocator> staged, StagedHealedLocator candidate) {
        for (int index = 0; index < staged.size(); index++) {
            StagedHealedLocator current = staged.get(index);
            if (sameLocator(current, candidate)) {
                return index;
            }
        }
        return -1;
    }

    private boolean sameLocator(StagedHealedLocator left, StagedHealedLocator right) {
        if (left == null || right == null) {
            return false;
        }
        return equalsNullable(left.getOriginalLocator(), right.getOriginalLocator())
                && equalsNullable(left.getTestAutomationName(), right.getTestAutomationName());
    }

    private boolean shouldReplace(StagedHealedLocator current, StagedHealedLocator candidate) {
        Integer currentScore = current == null ? null : current.getScoreConfianza();
        Integer candidateScore = candidate == null ? null : candidate.getScoreConfianza();

        if (candidateScore != null && currentScore != null) {
            return candidateScore >= currentScore;
        }
        return candidateScore != null || currentScore == null;
    }

    private boolean equalsNullable(String left, String right) {
        if (left == null) {
            return right == null;
        }
        return left.equals(right);
    }

    public List<StagedHealedLocator> getStaged(String executionId) {
        if (isBlank(executionId)) {
            return List.of();
        }

        List<StagedHealedLocator> staged = STAGED_BY_EXECUTION.get(executionId);
        if (staged == null) {
            return List.of();
        }

        synchronized (staged) {
            return List.copyOf(staged);
        }
    }

    public boolean hasStaged(String executionId) {
        return !getStaged(executionId).isEmpty();
    }

    public void clear(String executionId) {
        if (isBlank(executionId)) {
            return;
        }
        STAGED_BY_EXECUTION.remove(executionId);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
