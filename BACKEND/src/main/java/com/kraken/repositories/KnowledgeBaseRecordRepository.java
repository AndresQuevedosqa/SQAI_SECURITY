package com.kraken.repositories;

import com.kraken.models.KnowledgeBaseRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface KnowledgeBaseRecordRepository extends JpaRepository<KnowledgeBaseRecord, Long> {

    java.util.Optional<KnowledgeBaseRecord> findFirstBySourceTestCaseIdAndDeletedAtIsNull(String sourceTestCaseId);

    @Query("""
            SELECT k FROM KnowledgeBaseRecord k
                                                WHERE k.deletedAt IS NULL
                                                        AND (:sector IS NULL OR LOWER(k.sector) = LOWER(:sector))
              AND (:servicio IS NULL OR LOWER(k.service) = LOWER(:servicio))
              AND (:flujo IS NULL OR LOWER(k.flow) = LOWER(:flujo))
              AND (
                    :query IS NULL
                  OR LOWER(COALESCE(k.title, '')) LIKE LOWER(CONCAT('%', :query, '%'))
                                                          OR COALESCE(k.description, '') LIKE CONCAT('%', :query, '%')
                  )
            """)
    Page<KnowledgeBaseRecord> search(
            @Param("sector") String sector,
            @Param("servicio") String servicio,
            @Param("flujo") String flujo,
            @Param("query") String query,
            Pageable pageable
    );

    @Query("""
            SELECT k FROM KnowledgeBaseRecord k
                                                WHERE (:sector IS NULL OR LOWER(k.sector) = LOWER(:sector))
              AND (:servicio IS NULL OR LOWER(k.service) = LOWER(:servicio))
              AND (:flujo IS NULL OR LOWER(k.flow) = LOWER(:flujo))
              AND (
                    :query IS NULL
                  OR LOWER(COALESCE(k.title, '')) LIKE LOWER(CONCAT('%', :query, '%'))
                                                          OR COALESCE(k.description, '') LIKE CONCAT('%', :query, '%')
                  )
            """)
    Page<KnowledgeBaseRecord> searchIncludingDeleted(
            @Param("sector") String sector,
            @Param("servicio") String servicio,
            @Param("flujo") String flujo,
            @Param("query") String query,
            Pageable pageable
    );

        @Query("SELECT DISTINCT k.sector FROM KnowledgeBaseRecord k WHERE k.deletedAt IS NULL AND k.sector IS NOT NULL AND TRIM(k.sector) <> '' ORDER BY k.sector ASC")
    List<String> findDistinctSectores();

        @Query("SELECT DISTINCT k.service FROM KnowledgeBaseRecord k WHERE k.deletedAt IS NULL AND k.service IS NOT NULL AND TRIM(k.service) <> '' ORDER BY k.service ASC")
    List<String> findDistinctServicios();

        @Query("SELECT DISTINCT k.flow FROM KnowledgeBaseRecord k WHERE k.deletedAt IS NULL AND k.flow IS NOT NULL AND TRIM(k.flow) <> '' ORDER BY k.flow ASC")
    List<String> findDistinctFlujos();

    // Servicios disponibles para un sector dado (filtro bidireccional)
        @Query("SELECT DISTINCT k.service FROM KnowledgeBaseRecord k WHERE k.deletedAt IS NULL AND LOWER(k.sector) = LOWER(:sector) AND k.service IS NOT NULL AND TRIM(k.service) <> '' ORDER BY k.service ASC")
    List<String> findServiciosBySector(@Param("sector") String sector);

    // Sectores disponibles para un servicio dado (filtro bidireccional)
        @Query("SELECT DISTINCT k.sector FROM KnowledgeBaseRecord k WHERE k.deletedAt IS NULL AND LOWER(k.service) = LOWER(:servicio) AND k.sector IS NOT NULL AND TRIM(k.sector) <> '' ORDER BY k.sector ASC")
    List<String> findSectoresByServicio(@Param("servicio") String servicio);

    // Knowledge base records por test_estandard (flow)
        @Query("SELECT k FROM KnowledgeBaseRecord k WHERE k.deletedAt IS NULL AND LOWER(k.flow) = LOWER(:testEstandard)")
    Page<KnowledgeBaseRecord> findByTestEstandard(@Param("testEstandard") String testEstandard, Pageable pageable);

    // Filtrar por sector y opcionalmente por servicios
    @Query("""
            SELECT k FROM KnowledgeBaseRecord k
                                                WHERE k.deletedAt IS NULL
                                                        AND (:sector IS NULL OR LOWER(k.sector) = LOWER(:sector))
                            AND (:servicios IS NULL OR LOWER(k.service) IN (:servicios))
                        ORDER BY k.sector ASC, k.service ASC
            """)
    Page<KnowledgeBaseRecord> findBySectorAndServiciosIn(
            @Param("sector") String sector,
            @Param("servicios") List<String> servicios,
            Pageable pageable
    );

    // Simple: traer todos los sectores (ya existe pero para referencia clara)
    // List<String> findDistinctSectores();

    // Embedding sync queries
        List<KnowledgeBaseRecord> findByIsApproveTrueAndIsSyncedFalseAndDeletedAtIsNull();

        List<KnowledgeBaseRecord> findByIsApproveTrueAndDeletedAtIsNull();

        List<KnowledgeBaseRecord> findByIsApproveFalseAndIsSyncedTrueAndDeletedAtIsNull();

        List<KnowledgeBaseRecord> findByDeletedAtIsNotNullAndIsSyncedTrue();

        long countByIsSyncedTrueAndDeletedAtIsNull();

        long countByIsApproveTrueAndIsSyncedFalseAndDeletedAtIsNull();

        long countByIsApproveFalseAndIsSyncedTrueAndSyncedAtIsNotNullAndDeletedAtIsNull();

        long countByDeletedAtIsNotNullAndIsSyncedTrueAndSyncedAtIsNotNull();

        @Query("select count(k) from KnowledgeBaseRecord k where k.isApprove = true and k.isSynced = true and k.syncedAt is not null and k.deletedAt is null and k.updatedAt > k.syncedAt")
        long countApprovedAndUpdatedAfterSynced();

        @Query("select k from KnowledgeBaseRecord k where k.isApprove = true and k.isSynced = true and k.syncedAt is not null and k.deletedAt is null and k.updatedAt > k.syncedAt")
        List<KnowledgeBaseRecord> findApprovedSyncedAndUpdatedAfterSynced();
}
