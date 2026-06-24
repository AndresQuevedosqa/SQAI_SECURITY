package com.kraken.repositories;

import com.kraken.models.OrganizationAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repositorio para acceder y persistir registros de auditoría de organizaciones.
 */
@Repository
public interface OrganizationAuditLogRepository extends JpaRepository<OrganizationAuditLog, Long> {

    /**
     * Obtiene todos los registros de auditoría para una organización específica, ordenados por fecha descendente.
     */
    @Query("SELECT oal FROM OrganizationAuditLog oal WHERE oal.organizationId = :organizationId ORDER BY oal.createdAt DESC")
    Page<OrganizationAuditLog> findByOrganizationId(@Param("organizationId") String organizationId, Pageable pageable);

    /**
     * Obtiene registros de auditoría filtrados por organización, acción y fecha.
     */
    @Query("""
            SELECT oal FROM OrganizationAuditLog oal 
            WHERE oal.organizationId = :organizationId 
              AND (:action IS NULL OR oal.action = :action)
              AND (:fromDate IS NULL OR oal.createdAt >= :fromDate)
              AND (:toDate IS NULL OR oal.createdAt <= :toDate)
            ORDER BY oal.createdAt DESC
            """)
    Page<OrganizationAuditLog> findByFilters(
            @Param("organizationId") String organizationId,
            @Param("action") String action,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );

    /**
     * Obtiene registros de auditoría por usuario que realizó la acción.
     */
    @Query("SELECT oal FROM OrganizationAuditLog oal WHERE oal.createdBy = :userId ORDER BY oal.createdAt DESC")
    Page<OrganizationAuditLog> findByCreatedBy(@Param("userId") String userId, Pageable pageable);

    /**
     * Obtiene el último registro de auditoría para una organización.
     */
    @Query("SELECT oal FROM OrganizationAuditLog oal WHERE oal.organizationId = :organizationId ORDER BY oal.createdAt DESC LIMIT 1")
    OrganizationAuditLog findLastByOrganizationId(@Param("organizationId") String organizationId);

    /**
     * Obtiene registros de auditoría para una organización en un rango de fechas.
     */
    @Query("""
            SELECT oal FROM OrganizationAuditLog oal 
            WHERE oal.organizationId = :organizationId 
              AND oal.createdAt BETWEEN :fromDate AND :toDate
            ORDER BY oal.createdAt DESC
            """)
    List<OrganizationAuditLog> findByOrganizationIdAndDateRange(
            @Param("organizationId") String organizationId,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate
    );

    /**
     * Lista los created_by distintos de una organización para alimentar filtros.
     */
    @Query("SELECT DISTINCT oal.createdBy FROM OrganizationAuditLog oal WHERE oal.organizationId = :organizationId AND oal.createdBy IS NOT NULL AND oal.createdBy <> ''")
    List<String> findDistinctCreatedByByOrganizationId(@Param("organizationId") String organizationId);

        @Query("SELECT oal FROM OrganizationAuditLog oal WHERE oal.organizationId = :organizationId ORDER BY oal.createdAt DESC")
        List<OrganizationAuditLog> findByOrganizationIdOrderByCreatedAtDesc(@Param("organizationId") String organizationId);

        @Query("SELECT oal FROM OrganizationAuditLog oal WHERE oal.organizationId = :organizationId AND oal.createdBy = :createdBy ORDER BY oal.createdAt DESC")
        List<OrganizationAuditLog> findByOrganizationIdAndCreatedByOrderByCreatedAtDesc(
                        @Param("organizationId") String organizationId,
                        @Param("createdBy") String createdBy
        );

        /**
         * Valida si existe al menos un registro de auditoría para organizationId + createdBy.
         */
        boolean existsByOrganizationIdAndCreatedBy(String organizationId, String createdBy);
}
