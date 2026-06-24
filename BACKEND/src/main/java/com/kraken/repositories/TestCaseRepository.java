package com.kraken.repositories;

import com.kraken.models.TestCase;


import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
/**
 * Este repositorio facilita la gestión avanzada de casos de prueba, incluyendo validaciones de unicidad, consultas por estado de aprobación y sincronización, conteos específicos y filtrado por aplicaciones
 * de librería. Aprovecha las capacidades de Spring Data JPA para consultas automáticas y personalizadas.
 */

@Repository
public interface TestCaseRepository extends JpaRepository<TestCase, String>, JpaSpecificationExecutor<TestCase> {
    interface ReportingFunctionalTestCaseView {
        String getRandomId();
        String getAttributes();
        String getSteps();
        Boolean getApproved();
        Boolean getReady();
        LocalDateTime getExecutedAt();
        LocalDateTime getUpdatedAt();
        LocalDateTime getCreatedAt();
        Long getTestTypeId();
        String getTestTypeName();
        String getTestTypeSlug();
    }

    boolean existsByRandomId(String randomId);
    java.util.Optional<TestCase> findByRandomId(String randomId);
    java.util.Optional<TestCase> findByTestAutomationId(String testAutomationId);
    void deleteByRandomId(String randomId);

    @Query(value = """
        select tc.random_id as randomId,
               tc.attributes as attributes,
               tc.steps as steps,
               tc.is_approved as approved,
               tc.is_ready as ready,
               tc.executed_at as executedAt,
               tc.updated_at as updatedAt,
               tc.created_at as createdAt,
               tt.id as testTypeId,
               tt.name as testTypeName,
               tt.slug as testTypeSlug
        from test_case tc
        left join test_types tt on tt.id = tc.test_type_id
        where tc.deleted_at is null
          and tc.library_application_id in (:libraryApplicationIds)
        """, nativeQuery = true)
    List<ReportingFunctionalTestCaseView> findReportingFunctionalCasesByLibraryApplicationIds(
        @Param("libraryApplicationIds") List<String> libraryApplicationIds
    );

    @Override
    @EntityGraph(attributePaths = {
        "testType",
        "testStandardTransversal",
        "businessSector",
        "service",
        "approvedBy",
        "createdBy",
        "createdBy.profile",
        "libraryApplication"
    })
    java.util.Optional<TestCase> findById(String id);

    @Override
    @EntityGraph(attributePaths = {
        "testType",
        "testStandardTransversal",
        "businessSector",
        "service",
        "approvedBy",
        "createdBy",
        "createdBy.profile",
        "libraryApplication"
    })
    List<TestCase> findAll(Specification<TestCase> spec);

    java.util.List<com.kraken.models.TestCase> findByIsApprovedTrueAndIsSyncedFalseAndDeletedAtIsNull();

    java.util.List<com.kraken.models.TestCase> findByIsApprovedTrueAndDeletedAtIsNull();

    java.util.List<com.kraken.models.TestCase> findByIsApprovedFalseAndIsSyncedTrueAndDeletedAtIsNull();

    java.util.List<com.kraken.models.TestCase> findByDeletedAtIsNotNullAndIsSyncedTrue();

    long countByIsApprovedTrueAndIsSyncedFalseAndDeletedAtIsNull();

    long countByIsApprovedFalseAndIsSyncedTrueAndSyncedAtIsNotNullAndDeletedAtIsNull();

    long countByDeletedAtIsNotNullAndIsSyncedTrueAndSyncedAtIsNotNull();

    @org.springframework.data.jpa.repository.Query("select count(tc) from TestCase tc where tc.isApproved = true and tc.isSynced = true and tc.syncedAt is not null and tc.deletedAt is null and tc.updatedAt > tc.syncedAt")
    long countApprovedAndUpdatedAfterSynced();

    @EntityGraph(attributePaths = {
        "testType",
        "testStandardTransversal",
        "businessSector",
        "service",
        "approvedBy",
        "createdBy",
        "createdBy.profile",
        "libraryApplication"
    })
    List<TestCase> findByLibraryApplication_IdAndDeletedAtIsNull(String libraryApplicationId);

    @EntityGraph(attributePaths = {
        "testType",
        "testStandardTransversal",
        "businessSector",
        "service",
        "approvedBy",
        "createdBy",
        "createdBy.profile",
        "libraryApplication"
    })
    List<TestCase> findByLibraryApplicationIdInAndDeletedAtIsNull(List<String> libraryApplicationIds);

    @EntityGraph(attributePaths = {
        "testType",
        "testStandardTransversal",
        "businessSector",
        "service",
        "approvedBy",
        "createdBy",
        "createdBy.profile",
        "libraryApplication"
    })
    List<TestCase> findByLibraryApplicationIdInAndIsApprovedFalseAndDeletedAtIsNull(List<String> libraryApplicationIds);

    List<TestCase> findByCreatedAtBeforeAndIsApprovedFalse(LocalDateTime limite);
     List<TestCase> findByValidationStatusAndCreatedAtBefore(String validationStatus, LocalDateTime limit);
    List<TestCase> findByValidationStatusAndCreatedAtBeforeAndIsApprovedFalseAndDeletedAtIsNull(String validationStatus, LocalDateTime limit);

    @Query("""
        select distinct tc from TestCase tc
        join tc.createdBy u
        join u.organizations uo
        where tc.id in :ids
          and tc.deletedAt is null
          and uo.organization.id = :organizationId
          and uo.deletedAt is null
    """)
    List<TestCase> findAllByIdsAndOrgId(
        @Param("ids") List<String> ids,
        @Param("organizationId") String organizationId
    );

    @Query("""
        select distinct tc from TestCase tc
        join tc.createdBy u
        join u.organizations uo
        where tc.id in :ids
          and tc.moduleType = :moduleType
          and tc.deletedAt is null
          and uo.organization.id = :organizationId
          and uo.deletedAt is null
    """)
    List<TestCase> findAllByIdsAndOrgIdAndModuleType(
        @Param("ids") List<String> ids,
        @Param("organizationId") String organizationId,
        @Param("moduleType") String moduleType
    );

    @Modifying
    @Query("""
        update TestCase tc
        set tc.locked = :locked,
            tc.lockedAt = :lockedAt,
            tc.latestExportId = :latestExportId
        where tc.randomId = :id
    """)
    int updateLockAndLatestExport(
        @Param("id") String id,
        @Param("locked") boolean locked,
        @Param("lockedAt") LocalDateTime lockedAt,
        @Param("latestExportId") String latestExportId
    );

    @Modifying
    @Query("""
        update TestCase tc
        set tc.locked = false,
            tc.isReady = false,
            tc.unlockedBy = :unlockedBy,
            tc.unlockReason = :unlockReason,
            tc.unlockDate = :unlockDate
        where tc.randomId = :id
    """)
    int updateUnlock(
        @Param("id") String id,
        @Param("unlockedBy") String unlockedBy,
        @Param("unlockReason") String unlockReason,
        @Param("unlockDate") LocalDateTime unlockDate
    );

        @Query(value = """
        select tc.*
        from test_case tc
        left join test_case_exports tce on tc.latest_export_id = tce.id
        left join integration_connections ic on tce.connection_id = ic.id
        where tc.deleted_at is null
          and exists (
              select 1
              from user_organizations uo
              where uo.user_id = tc.created_by
            and uo.organization_id = :organizationId
            and uo.deleted_at is null
          )
        order by tc.updated_at desc
        """, countQuery = """
        select count(*)
        from test_case tc
        where tc.deleted_at is null
          and exists (
              select 1
              from user_organizations uo
              where uo.user_id = tc.created_by
                and uo.organization_id = :organizationId
                and uo.deleted_at is null
          )
    """, nativeQuery = true)
    Page<TestCase> findAllWithLatestExport(
        @Param("organizationId") String organizationId,
        Pageable pageable
    );

}
