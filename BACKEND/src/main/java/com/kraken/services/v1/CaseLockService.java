package com.kraken.services.v1;

import com.kraken.exceptions.CaseNotLockedException;
import com.kraken.models.TestCase;
import com.kraken.repositories.TestCaseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class CaseLockService {

    private final TestCaseRepository testCaseRepository;

    @Transactional
    public void lock(String testCaseId, String latestExportId) {
        LocalDateTime lockedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        int updated = testCaseRepository.updateLockAndLatestExport(testCaseId, true, lockedAt, latestExportId);

        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Test case not found: " + testCaseId);
        }
    }

    @Transactional
    public void unlock(String testCaseId, String adminUserId, String reason) {
        TestCase testCase = testCaseRepository.findById(testCaseId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Test case not found: " + testCaseId));

        if (!testCase.getLocked()) {
            throw new CaseNotLockedException("Test case is not locked: " + testCaseId);
        }

        LocalDateTime unlockDate = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        int updated = testCaseRepository.updateUnlock(testCaseId, adminUserId, reason, unlockDate);

        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Test case not found: " + testCaseId);
        }
    }
}
