package com.kraken.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * F8 — Executor dedicado para tareas asíncronas del AI proxy.
 *
 * <p>Sigue la convención del codebase ({@code StrategyAsyncConfig},
 * {@code RiskAnalysisAsyncConfig}): el executor se inyecta con
 * {@code @Qualifier} y se invoca vía {@code CompletableFuture.runAsync(task, executor)}.
 * NO usa la anotación {@code @Async} (incompatible con el patrón existente).
 *
 * <p>Diseñado para workloads I/O-bound: cada job bloquea su thread esperando
 * la respuesta de n8n (hasta {@code AI_JOB_TIMEOUT_MINUTES} minutos).
 *
 * <p>Política de rechazo {@link ThreadPoolExecutor.CallerRunsPolicy}: si el
 * pool y la queue están llenos, el thread submitter ejecuta el task él mismo.
 * Esto crea backpressure orgánica sin perder requests.
 *
 * @see com.kraken.services.v1.AiJobService
 * @since F8 (2026-06)
 */
@Configuration
public class AiJobAsyncConfig {

    @Bean(name = "aiTaskExecutor")
    public Executor aiTaskExecutor(
            @Value("${ai.pool.core-size:5}") int coreSize,
            @Value("${ai.pool.max-size:20}") int maxSize,
            @Value("${ai.pool.queue-size:50}") int queueSize,
            @Value("${ai.pool.keep-alive-seconds:120}") int keepAliveSeconds) {

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(queueSize);
        executor.setKeepAliveSeconds(keepAliveSeconds);
        executor.setAllowCoreThreadTimeOut(true);
        executor.setThreadNamePrefix("ai-task-");

        // CallerRunsPolicy: cuando pool + queue saturados, el thread que envía
        // el task lo ejecuta él mismo → backpressure natural, sin perder requests.
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());

        // En shutdown, esperar a que los jobs en flight terminen (max 60s).
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);

        executor.initialize();
        return executor;
    }
}
