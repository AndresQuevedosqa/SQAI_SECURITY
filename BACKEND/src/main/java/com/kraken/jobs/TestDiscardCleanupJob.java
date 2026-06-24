package com.kraken.jobs;

import com.kraken.models.TestCase;
import com.kraken.repositories.TestCaseDiscardHistoryRepository;
import com.kraken.repositories.TestCaseRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.List;
@Component
public class TestDiscardCleanupJob {
    private final TestCaseDiscardHistoryRepository repository;
    private final TestCaseRepository testCaseRepository;
    public TestDiscardCleanupJob(TestCaseDiscardHistoryRepository repository, TestCaseRepository testCaseRepository ) {
        this.repository = repository;
        this.testCaseRepository = testCaseRepository;
    }
    /**
     * Job que corre diariamente a las 5 PM.
     * Busca registros en estado DISCARDED con más de 7 días y los elimina.
     */
    @Scheduled(cron = "0 0 17 * * ?") // todos los días a las 5 PM
    public void cleanDiscardedCases() {
        LocalDateTime limite = LocalDateTime.now().minusDays(7);
        var antiguos = repository.findByStatusAndDiscardedAtBefore("DISCARDED", limite);
        List<TestCase> expired = testCaseRepository
            .findByValidationStatusAndCreatedAtBeforeAndIsApprovedFalseAndDeletedAtIsNull("PENDING_VALIDATION", limite);
        
        if (!antiguos.isEmpty()) {
            repository.deleteAll(antiguos);
            System.out.println("Eliminados " + antiguos.size() + " casos descartados antiguos");
        }
        
        if (!expired.isEmpty()) {
            testCaseRepository.deleteAll(expired);
            System.out.println("Eliminados " + expired.size() + " casos pendientes expirados");
        }
    }
}