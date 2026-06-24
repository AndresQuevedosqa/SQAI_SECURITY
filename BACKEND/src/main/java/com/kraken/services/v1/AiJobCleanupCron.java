package com.kraken.services.v1;

import com.kraken.repositories.TestCaseRequestRepository;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * F8 — Cron de mantenimiento de jobs AI.
 *
 * <p>Único responsable hoy: marcar como FAILED jobs zombies (status=RUNNING
 * cuyo startedAt es viejo, indicando que el pod murió mid-execution).
 *
 * <p>Limpieza de jobs viejos (hard delete de COMPLETED/FAILED/CANCELLED tras
 * N días) NO se incluye en F8.2 inicial: la tabla {@code test_case_requests}
 * tiene data analítica valiosa (test_cases_count, accepted_test_cases,
 * modified_test_cases) que NO queremos perder. Si en el futuro se desea
 * cleanup, evaluar primero qué métricas se pueden mover a otra tabla.
 *
 * <p>Funciona solo cuando el feature flag {@code ai.proxy.async-enabled=true}
 * porque en modo síncrono los jobs nunca quedan en RUNNING.
 *
 * @since F8 (2026-06)
 */
@Component
@RequiredArgsConstructor
public class AiJobCleanupCron {

    private static final Logger logger = LoggerFactory.getLogger(AiJobCleanupCron.class);

    private final TestCaseRequestRepository repository;

    @Value("${ai.proxy.async-enabled:false}")
    private boolean asyncEnabled;

    @Value("${ai.job.timeout-minutes:5}")
    private int jobTimeoutMinutes;

    /**
     * Cada 60s: marca como FAILED jobs en RUNNING cuya startedAt está hace más
     * de {@code ai.job.timeout-minutes} minutos. Estos son "zombies": el pod
     * los disparó pero murió antes de que el @Async completara.
     *
     * <p>Si el flag async está OFF, el cron es no-op (loguea debug y retorna).
     */
    @Scheduled(fixedDelay = 60_000L, initialDelay = 60_000L)
    public void markZombies() {
        if (!asyncEnabled) {
            logger.debug("[F8] markZombies skipped: ai.proxy.async-enabled=false");
            return;
        }
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(jobTimeoutMinutes);
        int count = repository.markRunningAsFailed(
                threshold,
                "Job timeout after " + jobTimeoutMinutes + " min — backend may have restarted during execution"
        );
        if (count > 0) {
            logger.warn("[F8] Marked {} zombie job(s) as FAILED (status=RUNNING older than {})", count, threshold);
        } else {
            logger.debug("[F8] markZombies: 0 zombies found");
        }
    }
}
