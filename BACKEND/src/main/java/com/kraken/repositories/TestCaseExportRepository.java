package com.kraken.repositories;

import com.kraken.dto.projections.ExportHistoryProjection;
import com.kraken.dto.responses.v1.ExportHistoryItemResponseDTO;
import com.kraken.models.TestCaseExport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TestCaseExportRepository extends JpaRepository<TestCaseExport, String> {


    List<TestCaseExport> findByTestCaseIdAndOrganizationIdOrderByExportDateDesc(String testCaseId, String organizationId);

    List<TestCaseExport> findByTestAutomationIdAndOrganizationIdOrderByExportDateDesc(String testAutomationId, String organizationId);

        @Query(value = """
            select e from TestCaseExport e
            left join fetch e.connection c
            where e.testCaseId = :testCaseId
            and e.organizationId = :organizationId
            order by e.exportDate desc
        """, countQuery = """
            select count(e) from TestCaseExport e
            where e.testCaseId = :testCaseId
            and e.organizationId = :organizationId
        """)
        Page<TestCaseExport> findByTestCaseIdAndOrganizationIdOrderByExportDateDesc(
            @Param("testCaseId") String testCaseId,
            @Param("organizationId") String organizationId,
            Pageable pageable
        );

    List<TestCaseExport> findByExecutionBatchIdAndOrganizationId(String executionBatchId, String organizationId);

    @Query(value = """
        select new com.kraken.dto.responses.v1.ExportHistoryItemResponseDTO(
            e.id, e.testCaseId, c.id, c.provider, c.project, c.environment,
            e.sprintOrFolder, e.externalId, e.externalUrl, e.exportStatus,
            e.errorDetail, e.exportDate, e.executionBatchId
        )
        from TestCaseExport e
        left join e.connection c
        where e.executionBatchId = :executionBatchId
          and e.organizationId = :organizationId
        order by e.exportDate desc
    """)
    List<ExportHistoryItemResponseDTO> findHistoryByExecutionBatchIdAndOrganizationId(
        @Param("executionBatchId") String executionBatchId,
        @Param("organizationId") String organizationId
    );

    Page<TestCaseExport> findByOrganizationId(String organizationId, Pageable pageable);

    @Query(value = """
        select e from TestCaseExport e
        left join fetch e.connection c
        where e.organizationId = :organizationId
        order by e.exportDate desc
    """, countQuery = """
        select count(e) from TestCaseExport e
        where e.organizationId = :organizationId
    """)
    Page<TestCaseExport> findByOrganizationIdOrderByExportDateDesc(
        @Param("organizationId") String organizationId,
        Pageable pageable
    );

    @Query(value = """
        select e from TestCaseExport e
        left join fetch e.connection c
        where e.organizationId = :organizationId
          and e.exportedBy = :exportedBy
        order by e.exportDate desc
    """, countQuery = """
        select count(e) from TestCaseExport e
        where e.organizationId = :organizationId
          and e.exportedBy = :exportedBy
    """)
    Page<TestCaseExport> findByOrganizationIdAndExportedByOrderByExportDateDesc(
        @Param("organizationId") String organizationId,
        @Param("exportedBy") String exportedBy,
        Pageable pageable
    );

    @Query(value = """
        SELECT e.id, e.test_case_id, c.id AS connection_id, c.provider, c.project, c.environment,
               e.sprint_or_folder, e.external_id, e.external_url, e.export_status,
               e.error_detail, e.export_date, e.execution_batch_id
        FROM test_case_exports e
        INNER JOIN (
            SELECT id FROM test_case_exports
            WHERE organization_id = :organizationId
            ORDER BY export_date DESC
            LIMIT :#{#pageable.pageSize} OFFSET :#{#pageable.offset}
        ) ids ON e.id = ids.id
        LEFT JOIN integration_connections c ON e.connection_id = c.id
        ORDER BY e.export_date DESC
    """, countQuery = """
        SELECT count(*) FROM test_case_exports
        WHERE organization_id = :organizationId
    """, nativeQuery = true)
    Page<ExportHistoryProjection> findHistoryByOrganizationId(
        @Param("organizationId") String organizationId,
        Pageable pageable
    );

    @Query(value = """
        SELECT e.id, e.test_case_id, c.id AS connection_id, c.provider, c.project, c.environment,
               e.sprint_or_folder, e.external_id, e.external_url, e.export_status,
               e.error_detail, e.export_date, e.execution_batch_id
        FROM test_case_exports e
        INNER JOIN (
            SELECT id FROM test_case_exports
            WHERE organization_id = :organizationId
              AND exported_by = :exportedBy
            ORDER BY export_date DESC
            LIMIT :#{#pageable.pageSize} OFFSET :#{#pageable.offset}
        ) ids ON e.id = ids.id
        LEFT JOIN integration_connections c ON e.connection_id = c.id
        ORDER BY e.export_date DESC
    """, countQuery = """
        SELECT count(*) FROM test_case_exports
        WHERE organization_id = :organizationId
          AND exported_by = :exportedBy
    """, nativeQuery = true)
    Page<ExportHistoryProjection> findHistoryByOrganizationIdAndExportedBy(
        @Param("organizationId") String organizationId,
        @Param("exportedBy") String exportedBy,
        Pageable pageable
    );

    @Query(value = """
        select new com.kraken.dto.responses.v1.ExportHistoryItemResponseDTO(
            e.id,
            e.testCaseId,
            c.id,
            c.provider,
            c.project,
            c.environment,
            e.sprintOrFolder,
            e.externalId,
            e.externalUrl,
            e.exportStatus,
            e.errorDetail,
            e.exportDate,
            e.executionBatchId
        )
        from TestCaseExport e
        left join e.connection c
        where e.testCaseId = :testCaseId
          and e.organizationId = :organizationId
        order by e.exportDate desc
    """, countQuery = """
        select count(e) from TestCaseExport e
        where e.testCaseId = :testCaseId
          and e.organizationId = :organizationId
    """)
    Page<ExportHistoryItemResponseDTO> findHistoryByTestCaseIdAndOrganizationId(
        @Param("testCaseId") String testCaseId,
        @Param("organizationId") String organizationId,
        Pageable pageable
    );
}
