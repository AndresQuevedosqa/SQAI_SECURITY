package com.kraken.services.v1;

import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.ExportAuditLog;
import com.kraken.models.IntegrationConnection;
import com.kraken.repositories.ExportAuditLogRepository;
import com.kraken.repositories.IntegrationConnectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final ExportAuditLogRepository exportAuditLogRepository;
    private final IntegrationConnectionRepository integrationConnectionRepository;

    @Transactional
    public ExportAuditLog insertLog(String batchId,
                                    String userId,
                                    String orgId,
                                    String connectionId,
                                    String sprintOrFolder,
                                    int totalCases,
                                    int success,
                                    int failed,
                                    String operationStatus,
                                    String errorCode) {
        IntegrationConnection connection = integrationConnectionRepository.findById(connectionId)
            .orElseThrow(() -> new ResourceNotFoundException("Connection not found"));

        ExportAuditLog log = ExportAuditLog.builder()
            .timestamp(LocalDateTime.now())
            .userId(userId)
            .organizationId(orgId)
            .connection(connection)
            .sprintOrFolder(sprintOrFolder)
            .casesCount(totalCases)
            .casesSuccess(success)
            .casesFailed(failed)
            .operationStatus(operationStatus)
            .executionBatchId(batchId)
            .errorCode(errorCode)
            .build();

        return exportAuditLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public Page<ExportAuditLog> findByOrgId(String orgId, AuditLogFilters filters, Pageable pageable) {
        if (filters == null) {
            return exportAuditLogRepository.findByOrganizationIdOrderByTimestampDesc(orgId, pageable);
        }

        String status = filters.operationStatus() != null && !filters.operationStatus().isBlank()
            ? filters.operationStatus() : null;
        String provider = filters.provider() != null && !filters.provider().isBlank()
            ? filters.provider() : null;
        LocalDateTime from = filters.from();
        LocalDateTime to = filters.to();

        boolean hasStatus = status != null;
        boolean hasProvider = provider != null;
        boolean hasDates = from != null && to != null;

        if (hasStatus || hasProvider || hasDates) {
            return exportAuditLogRepository.findByFilters(
                orgId, status, provider, from, to, pageable);
        }

        return exportAuditLogRepository.findByOrganizationIdOrderByTimestampDesc(orgId, pageable);
    }

    public record AuditLogFilters(String operationStatus, String provider, LocalDateTime from, LocalDateTime to) {
    }
}
