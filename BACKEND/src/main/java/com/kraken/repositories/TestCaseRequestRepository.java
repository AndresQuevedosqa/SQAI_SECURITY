package com.kraken.repositories;

import com.kraken.models.TestCaseRequest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
/**
 * Este repositorio facilita la gestión y búsqueda de solicitudes de casos de prueba, permitiendo consultas específicas por rango de fechas, usuario creador y por identificador
 * único de la petición. Aprovecha las capacidades de Spring Data JPA para consultas automáticas y personalizadas.
 */

public interface TestCaseRequestRepository extends JpaRepository<TestCaseRequest, Long> {
    List<TestCaseRequest> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);
    List<TestCaseRequest> findByCreatedAtBetweenAndUser_UsernameContainingIgnoreCase(LocalDateTime from, LocalDateTime to, String username);
    Optional<TestCaseRequest> findByRequestId(String requestId);
    Optional<TestCaseRequest> findByRequestIdAndLibraryApplicationId(String requestId, String libraryApplicationId);
    //Metodo generado para buscar por por prompts
    //Optional<TestCaseRequest> findByPrompt(String prompt);
    List<TestCaseRequest> findByLibraryApplicationIdInAndCreatedAtBetween(List<String> libraryApplicationIds, LocalDateTime start, LocalDateTime end);

    @EntityGraph(attributePaths = { "user", "user.profile" })
    List<TestCaseRequest> findTop5ByLibraryApplicationIdInAndCreatedAtBetweenOrderByCreatedAtDesc(
            List<String> libraryApplicationIds,
            LocalDateTime start,
            LocalDateTime end);

    // ============================================================
    // F8 (2026-06) — async pattern queries.
    // Doc: SQAi_AI/Docs/F8-1-4-POOL-TUNING.md
    // ============================================================

    /**
     * Marca como FAILED jobs zombies: aquellos con status=RUNNING cuyo started_at
     * es anterior al threshold (típicamente NOW - 5min). Estos jobs quedaron
     * huérfanos porque el pod murió mid-execution.
     *
     * @param threshold cualquier RUNNING con startedAt &lt; threshold se marca FAILED
     * @param reason mensaje persistido en la columna error
     * @return número de jobs zombies marcados
     */
    @Modifying
    @Transactional
    @Query("UPDATE TestCaseRequest t SET t.status = 'FAILED', t.error = :reason, " +
            "t.completedAt = CURRENT_TIMESTAMP " +
            "WHERE t.status = 'RUNNING' AND t.startedAt < :threshold")
    int markRunningAsFailed(@Param("threshold") LocalDateTime threshold,
                            @Param("reason") String reason);

    /**
     * Cuenta jobs por status (para métricas y gauges). Útil para
     * {@code ai.jobs.in.flight} (status=RUNNING).
     *
     * @param status valor del enum JobStatus (ej. "RUNNING", "PENDING")
     * @return cantidad de filas con ese status
     */
    @Query("SELECT COUNT(t) FROM TestCaseRequest t WHERE t.status = :status")
    long countByStatus(@Param("status") String status);
}
