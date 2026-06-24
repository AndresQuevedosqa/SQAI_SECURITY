package com.kraken.repositories;

import com.kraken.models.SelfHealingEvent;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SelfHealingEventRepository extends JpaRepository<SelfHealingEvent, String> {

    List<SelfHealingEvent> findByExecutionIdOrderByCreatedAtAsc(String executionId);

    List<SelfHealingEvent> findByExecutionIdAndOrganizationIdOrderByCreatedAtAsc(String executionId, String organizationId);

    Page<SelfHealingEvent> findByOrganizationIdOrderByCreatedAtDesc(String organizationId, Pageable pageable);

    @Query("SELECT DISTINCT e.executionId FROM SelfHealingEvent e WHERE e.executionId IN :executionIds")
    List<String> findExecutionIdsWithEvents(@Param("executionIds") List<String> executionIds);

        @Query("""
            SELECT e
            FROM SelfHealingEvent e
            WHERE e.organizationId = :organizationId
              AND (:fromDate IS NULL OR e.createdAt >= :fromDate)
              AND (:toDate IS NULL OR e.createdAt < :toDate)
              AND (:userId IS NULL OR e.userId = :userId)
              AND (:scriptFilter IS NULL
               OR LOWER(COALESCE(e.scriptName, '')) LIKE LOWER(CONCAT('%', :scriptFilter, '%'))
               OR LOWER(COALESCE(e.scriptId, '')) LIKE LOWER(CONCAT('%', :scriptFilter, '%')))
              AND (:status IS NULL OR LOWER(COALESCE(e.eventStatus, '')) = LOWER(:status))
            ORDER BY e.createdAt DESC
            """)
        Page<SelfHealingEvent> findAuditByOrganizationWithFilters(
            @Param("organizationId") String organizationId,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            @Param("userId") String userId,
            @Param("scriptFilter") String scriptFilter,
            @Param("status") String status,
            Pageable pageable);

            @Query("""
                SELECT COUNT(e)
                FROM SelfHealingEvent e
                WHERE e.organizationId = :organizationId
                  AND (:fromDate IS NULL OR e.createdAt >= :fromDate)
                  AND (:toDate IS NULL OR e.createdAt < :toDate)
                """)
            long countByOrganizationInRange(
                @Param("organizationId") String organizationId,
                @Param("fromDate") LocalDateTime fromDate,
                @Param("toDate") LocalDateTime toDate);

            @Query("""
                SELECT COUNT(e)
                FROM SelfHealingEvent e
                WHERE e.organizationId = :organizationId
                  AND (:fromDate IS NULL OR e.createdAt >= :fromDate)
                  AND (:toDate IS NULL OR e.createdAt < :toDate)
                  AND UPPER(COALESCE(e.eventStatus, '')) IN ('HEALED', 'WARNING')
                """)
            long countSuccessfulByOrganizationInRange(
                @Param("organizationId") String organizationId,
                @Param("fromDate") LocalDateTime fromDate,
                @Param("toDate") LocalDateTime toDate);

            @Query("""
                SELECT COUNT(DISTINCT e.scriptId)
                FROM SelfHealingEvent e
                WHERE e.organizationId = :organizationId
                  AND (:fromDate IS NULL OR e.createdAt >= :fromDate)
                  AND (:toDate IS NULL OR e.createdAt < :toDate)
                  AND UPPER(COALESCE(e.eventStatus, '')) IN ('HEALED', 'WARNING')
                """)
            long countDistinctCorrectedScriptsByOrganizationInRange(
                @Param("organizationId") String organizationId,
                @Param("fromDate") LocalDateTime fromDate,
                @Param("toDate") LocalDateTime toDate);
}