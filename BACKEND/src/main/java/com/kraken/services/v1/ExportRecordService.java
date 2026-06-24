package com.kraken.services.v1;

import com.kraken.models.IntegrationConnection;
import com.kraken.models.TestCaseExport;
import com.kraken.repositories.TestCaseExportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * FEAT-06 B-18: Helper transaccional para persistir el registro de exportación.
 */
@Service
@RequiredArgsConstructor
public class ExportRecordService {

    private final TestCaseExportRepository testCaseExportRepository;

    @Transactional
    public String saveExported(ExportResult result,
                               IntegrationConnection connection,
                               String batchId,
                               String sprintOrFolder,
                               String userId,
                               String orgId,
                               String testAutomationId) {
        TestCaseExport record = TestCaseExport.builder()
            .testAutomationId(testAutomationId)
            .connection(connection)
            .externalId(result.externalId())
            .providerCaseReference(result.providerCaseReference())
            .exportStatus("EXPORTED")
            .exportDate(LocalDateTime.now())
            .exportedBy(userId)
            .organizationId(orgId)
            .executionBatchId(batchId)
            .sprintOrFolder(sprintOrFolder)
            .externalUrl(result.externalUrl())
            .build();

        TestCaseExport saved = testCaseExportRepository.saveAndFlush(record);
        return saved.getId();
    }

    @Transactional
    public void saveFailed(ExportResult result,
                           IntegrationConnection connection,
                           String batchId,
                           String sprintOrFolder,
                           String userId,
                           String orgId,
                           String testAutomationId) {
        TestCaseExport record = TestCaseExport.builder()
            .testAutomationId(testAutomationId)
            .connection(connection)
            .providerCaseReference(result.providerCaseReference())
            .exportStatus("EXPORT_ERROR")
            .errorDetail(result.errorDetail())
            .exportDate(LocalDateTime.now())
            .exportedBy(userId)
            .organizationId(orgId)
            .executionBatchId(batchId)
            .sprintOrFolder(sprintOrFolder)
            .build();

        testCaseExportRepository.save(record);
    }


}
