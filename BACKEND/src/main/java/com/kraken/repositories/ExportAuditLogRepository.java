package com.kraken.repositories;

import com.kraken.models.ExportAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface ExportAuditLogRepository extends org.springframework.data.repository.Repository<ExportAuditLog, String> {

    ExportAuditLog save(ExportAuditLog log);

    Optional<ExportAuditLog> findByExecutionBatchId(String executionBatchId);

    Page<ExportAuditLog> findByOrganizationIdOrderByTimestampDesc(String organizationId, Pageable pageable);

    Page<ExportAuditLog> findByOrganizationIdAndOperationStatusOrderByTimestampDesc(
        String organizationId,
        String operationStatus,
        Pageable pageable
    );

    @org.springframework.data.jpa.repository.Query("""
        select e from ExportAuditLog e
        where e.organizationId = :organizationId
          and e.timestamp between :from and :to
        order by e.timestamp desc
    """)
    Page<ExportAuditLog> findByOrganizationIdAndTimestampBetween(
        @Param("organizationId") String organizationId,
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to,
        Pageable pageable
    );

    @org.springframework.data.jpa.repository.Query("""
        select e from ExportAuditLog e
        join e.connection c
        where e.organizationId = :organizationId
          and (:operationStatus is null or e.operationStatus = :operationStatus)
          and (:provider is null or c.provider = :provider)
          and (cast(:from as timestamp) is null or e.timestamp >= :from)
          and (cast(:to as timestamp) is null or e.timestamp <= :to)
        order by e.timestamp desc
    """)
    Page<ExportAuditLog> findByFilters(
        @Param("organizationId") String organizationId,
        @Param("operationStatus") String operationStatus,
        @Param("provider") String provider,
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to,
        Pageable pageable
    );
}
