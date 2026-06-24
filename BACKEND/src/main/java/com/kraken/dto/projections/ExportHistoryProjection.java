package com.kraken.dto.projections;

import java.time.LocalDateTime;

/**
 * Spring Data native query projection for export history queries (deferred-join pattern).
 */
public interface ExportHistoryProjection {
    String getId();
    Long getTestCaseId();
    String getConnectionId();
    String getProvider();
    String getProject();
    String getEnvironment();
    String getSprintOrFolder();
    String getExternalId();
    String getExternalUrl();
    String getExportStatus();
    String getErrorDetail();
    LocalDateTime getExportDate();
    String getExecutionBatchId();
}
