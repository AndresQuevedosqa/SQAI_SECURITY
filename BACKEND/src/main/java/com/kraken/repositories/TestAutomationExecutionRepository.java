package com.kraken.repositories;

import com.kraken.models.TestAutomationExecution;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;
import java.time.LocalDateTime;
import java.time.LocalDate;

@Repository
public interface TestAutomationExecutionRepository extends JpaRepository<TestAutomationExecution, String> {

        @EntityGraph(attributePaths = {
                        "testAutomation",
                        "testAutomation.libraryApplication",
                        "user"
        })
        Optional<TestAutomationExecution> findDetailedById(String id);

        List<TestAutomationExecution> findByTestAutomation_LibraryApplicationIdOrderByCreatedAtDesc(
                        String libraryApplicationId);

        /**
         * Reporting Dashboard — fix de performance (proyección SIN LOBs).
         * La entidad {@code TestAutomationExecution} tiene columnas LONGTEXT
         * ({@code report} ~148 MB acumulado en DEV, {@code logs}) que el dashboard
         * NO usa, pero que se cargaban al traer la entidad completa
         * (SELECT * ≈ 81 s vs proyección ≈ 0.13 s — 600x). Esta proyección trae solo
         * las columnas necesarias para agregados y actividad reciente, con JOIN a la
         * automation (nombre/tipo) y LEFT JOIN al usuario (creador). Se filtra por
         * {@code test_automation_id IN (:automationIds)} + rango de fechas (BETWEEN
         * inclusivo, igual que el filtro previo en memoria).
         */
        public interface AutomationExecutionSummary {
                String getId();
                TestAutomationExecution.ExecutionStatus getStatus();
                java.time.LocalDateTime getCreatedAt();
                String getAutomationId();
                String getAutomationName();
                com.kraken.models.TestAutomation.TestAutomationType getAutomationType();
                String getCreatorUsername();
                String getCreatedBy();
        }

        @Query("""
                        SELECT e.id AS id, e.status AS status, e.createdAt AS createdAt,
                               ta.id AS automationId, ta.name AS automationName, ta.type AS automationType,
                               u.username AS creatorUsername, e.createdBy AS createdBy
                        FROM TestAutomationExecution e
                        JOIN e.testAutomation ta
                        LEFT JOIN e.user u
                        WHERE ta.id IN :automationIds
                          AND e.createdAt BETWEEN :from AND :to
                        ORDER BY e.createdAt DESC
                        """)
        List<AutomationExecutionSummary> findExecutionSummariesByAutomationIdsAndDateRange(
                        @Param("automationIds") List<String> automationIds,
                        @Param("from") LocalDateTime from,
                        @Param("to") LocalDateTime to);

        List<TestAutomationExecution> findByTestAutomationIdOrderByCreatedAtDesc(String testAutomationId);

        List<TestAutomationExecution> findByStatus(TestAutomationExecution.ExecutionStatus status);

        List<TestAutomationExecution> findByCreatedByOrderByCreatedAtDesc(String userId);

        @Query(value = "SELECT e.* FROM test_automation_executions e " +
                        "INNER JOIN test_automations ta ON e.test_automation_id = ta.id " +
                        "WHERE ta.library_application_id = :appId " +
                        "ORDER BY e.created_at DESC " +
                        "LIMIT :limit", nativeQuery = true)
        List<TestAutomationExecution> findByTestAutomation_LibraryApplicationIdWithLimit(
                        @Param("appId") String applicationId,
                        @Param("limit") int limit);

        @Query(value = "SELECT e.* FROM test_automation_executions e " +
                        "INNER JOIN test_automations ta ON e.test_automation_id = ta.id " +
                        "WHERE ta.library_application_id = :appId " +
                        "ORDER BY e.created_at DESC " +
                        "LIMIT :limit OFFSET :offset", nativeQuery = true)
        List<TestAutomationExecution> findByTestAutomation_LibraryApplicationIdPaginatedManual(
                        @Param("appId") String applicationId,
                        @Param("offset") int offset,
                        @Param("limit") int limit);

        @EntityGraph(attributePaths = {
                        "testAutomation",
                        "user",
                        "user.profile"
        })
        Page<TestAutomationExecution> findByTestAutomation_LibraryApplication_IdOrderByCreatedAtDesc(
                        @Param("appId") String applicationId,
                        Pageable pageable);

           @EntityGraph(attributePaths = {
                                    "testAutomation",
                                    "user"
           })
           @Query("""
                                    SELECT e
                                    FROM TestAutomationExecution e
                                    JOIN e.testAutomation ta
                                    LEFT JOIN e.user u
                                    WHERE ta.libraryApplication.id = :appId
                                         AND (:fromDate IS NULL OR e.createdAt >= :fromDate)
                                         AND (:toDate IS NULL OR e.createdAt < :toDate)
                                         AND (:userFilter IS NULL
                                                 OR LOWER(COALESCE(u.username, '')) LIKE LOWER(CONCAT('%', :userFilter, '%'))
                                                 OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :userFilter, '%')))
                                         AND (:scriptFilter IS NULL
                                                 OR LOWER(COALESCE(ta.name, '')) LIKE LOWER(CONCAT('%', :scriptFilter, '%'))
                                                 OR LOWER(COALESCE(ta.title, '')) LIKE LOWER(CONCAT('%', :scriptFilter, '%')))
                                    ORDER BY e.createdAt DESC
                                    """)
           Page<TestAutomationExecution> findExecutionHistoryWithFilters(
                                    @Param("appId") String applicationId,
                                    @Param("fromDate") LocalDateTime fromDate,
                                    @Param("toDate") LocalDateTime toDate,
                                    @Param("userFilter") String userFilter,
                                    @Param("scriptFilter") String scriptFilter,
                                    Pageable pageable);

        @Query("SELECT COUNT(e) FROM TestAutomationExecution e " +
                        "JOIN e.testAutomation ta " +
                        "WHERE ta.libraryApplication.id = :appId")
        long countByTestAutomation_LibraryApplicationId(@Param("appId") String applicationId);

        /**
         * Proyección de contadores en vivo por automatización, derivados de las
         * filas reales de {@code test_automation_executions}. Reemplaza el uso de
         * los campos agregados almacenados en {@code test_automations}, que podían
         * quedar desincronizados (contador > 0 sin filas de ejecución).
         */
        public interface ExecutionCountProjection {
                String getAutomationId();

                int getTotal();

                int getPassed();

                int getFailed();
        }

        @Query(value = "SELECT e.test_automation_id AS automationId, " +
                        "COUNT(*) AS total, " +
                        "SUM(CASE WHEN e.status = 'PASSED' THEN 1 ELSE 0 END) AS passed, " +
                        "SUM(CASE WHEN e.status = 'FAILED' THEN 1 ELSE 0 END) AS failed " +
                        "FROM test_automation_executions e " +
                        "WHERE e.test_automation_id IN (:ids) " +
                        "GROUP BY e.test_automation_id", nativeQuery = true)
        List<ExecutionCountProjection> countLiveByAutomationIds(@Param("ids") List<String> ids);

        public interface PlatformStatsProjection {
                String getType();
                int getTotal();
                java.sql.Date getDate();
        }

        public interface HistoricalStatsProjection {
                String getDate();

                int getPassed();

                int getFailed();

                int getPending();
        }

        public interface HourlyExecutionStatsProjection {
                String getHour();

                int getPassed();

                int getFailed();

                int getPending();
        }

        @Query(value = "SELECT " +
                        "DATE_FORMAT(e.created_at, '%H:00') as hour, " +
                        "SUM(CASE WHEN e.status = 'PASSED' THEN 1 ELSE 0 END) as passed, " +
                        "SUM(CASE WHEN e.status = 'FAILED' THEN 1 ELSE 0 END) as failed, " +
                        "SUM(CASE WHEN e.status = 'PENDING' THEN 1 ELSE 0 END) as pending " +
                        "FROM test_automation_executions e " +
                        "JOIN test_automations ta ON ta.id = e.test_automation_id " +
                        "WHERE DATE(e.created_at) = CURRENT_DATE " +
                        "AND ta.library_application_id = :libraryApplicationId " +
                        "GROUP BY DATE_FORMAT(e.created_at, '%H:00') " +
                        "ORDER BY hour", nativeQuery = true)
        List<HourlyExecutionStatsProjection> findHourlyExecutionStats(
                        @Param("libraryApplicationId") String libraryApplicationId);

        @Query("SELECT " +
                        "FUNCTION('DATE_FORMAT', e.createdAt, '%Y-%m-%d') as date, " +
                        "SUM(CASE WHEN e.status = 'PASSED' THEN 1 ELSE 0 END) as passed, " +
                        "SUM(CASE WHEN e.status = 'FAILED' THEN 1 ELSE 0 END) as failed, " +
                        "SUM(CASE WHEN e.status = 'PENDING' THEN 1 ELSE 0 END) as pending " +
                        "FROM TestAutomationExecution e " +
                        "WHERE e.createdAt >= :startDate " +
                        "AND e.testAutomation.libraryApplication.id = :libraryApplicationId " +
                        "GROUP BY FUNCTION('DATE_FORMAT', e.createdAt, '%Y-%m-%d') " +
                        "ORDER BY date DESC")
        List<HistoricalStatsProjection> findHistoricalStats(
                        @Param("startDate") LocalDateTime startDate,
                        @Param("libraryApplicationId") String libraryApplicationId);

        @Query(value = """
                        SELECT
                        ta.type,
                        COUNT(ta.type) AS total,
                        MAX(DATE(ta.created_at)) AS date
                        FROM test_automations ta
                        JOIN library_applications la ON ta.library_application_id = la.id
                        WHERE ta.created_at >= :startDate
                        AND ta.created_at < :endDate
                        AND la.id = :libraryApplicationId
                        GROUP BY ta.type
                        ORDER BY COUNT(ta.type) DESC
                        """, nativeQuery = true)
        List<PlatformStatsProjection> findPlatformStats(
                        @Param("startDate") LocalDateTime startDate,
                        @Param("endDate") LocalDateTime endDate,
                        @Param("libraryApplicationId") String libraryApplicationId);
}