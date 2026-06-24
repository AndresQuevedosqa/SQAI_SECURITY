package com.kraken.services.v1;

import com.kraken.enums.JobStatus;
import com.kraken.models.AsyncTask;
import com.kraken.repositories.AsyncTaskRepository;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Servicio genérico para ejecutar llamadas lentas (típicamente a n8n) de forma
 * asíncrona, esquivando el timeout fijo de 45s del Azure SWA Linked Backend
 * (BUG-04). Mismo patrón submit+poll que F8 ({@code AiJobService}), pero
 * genérico: cualquier endpoint puede envolver su trabajo en un {@link Callable}
 * que devuelve el resultado serializado (JSON) a persistir.
 *
 * <p>Reutiliza el executor {@code aiTaskExecutor} (I/O-bound, CallerRunsPolicy).
 */
@Service
@RequiredArgsConstructor
public class AsyncTaskService {

    private static final Logger logger = LoggerFactory.getLogger(AsyncTaskService.class);

    private final AsyncTaskRepository repository;

    @Qualifier("aiTaskExecutor")
    private final Executor aiTaskExecutor;

    /**
     * Crea una tarea en estado PENDING, dispara su ejecución en background y
     * devuelve el id inmediatamente (el caller responde 202 y luego hace polling).
     *
     * <p>⚠️ NO anotar con {@code @Transactional}: el {@code save()} debe commitear
     * antes de que el task async consulte la fila (mismo razonamiento que
     * {@code AiJobService.submitJob}).
     *
     * @param taskType  discriminador (p.ej. SIMILITUDE, PRIORITIZE)
     * @param createdBy id del usuario autenticado (para ownership en el polling)
     * @param work      trabajo que produce el resultado serializado (JSON)
     * @return id único de la tarea
     */
    public String submit(String taskType, String createdBy, Callable<String> work) {
        String id = UUID.randomUUID().toString();

        AsyncTask task = new AsyncTask();
        task.setId(id);
        task.setTaskType(taskType);
        task.setStatus(JobStatus.PENDING.name());
        task.setCreatedBy(createdBy);
        task.setCreatedAt(LocalDateTime.now());
        repository.save(task);

        logger.info("[async-task] submitted id={}, type={}, createdBy={}", id, taskType, createdBy);

        CompletableFuture.runAsync(() -> execute(id, work), aiTaskExecutor)
                .exceptionally(ex -> {
                    logger.error("[async-task] unhandled exception in {}: {}", id, ex.getMessage(), ex);
                    return null;
                });

        return id;
    }

    /**
     * Ejecuta el trabajo y persiste el resultado/estado. Tolerante a fallos:
     * cualquier excepción deja la tarea en FAILED con el mensaje de error.
     */
    @Transactional
    public void execute(String id, Callable<String> work) {
        AsyncTask task = repository.findById(id).orElse(null);
        if (task == null) {
            logger.warn("[async-task] execute: not found id={}, skip", id);
            return;
        }

        task.setStatus(JobStatus.RUNNING.name());
        task.setStartedAt(LocalDateTime.now());
        repository.save(task);

        try {
            String result = work.call();
            task.setResult(result);
            task.setErrorMessage(null);
            task.setStatus(JobStatus.COMPLETED.name());
        } catch (Exception ex) {
            logger.error("[async-task] {} failed: {}", id, ex.getMessage(), ex);
            task.setErrorMessage(truncate(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName(), 1900));
            task.setStatus(JobStatus.FAILED.name());
        }
        task.setCompletedAt(LocalDateTime.now());
        repository.save(task);
        logger.info("[async-task] {} -> {}", id, task.getStatus());
    }

    public Optional<AsyncTask> findById(String id) {
        return repository.findById(id);
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
