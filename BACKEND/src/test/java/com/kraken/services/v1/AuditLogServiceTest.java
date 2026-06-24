package com.kraken.services.v1;

import com.kraken.models.ExportAuditLog;
import com.kraken.models.IntegrationConnection;
import com.kraken.repositories.ExportAuditLogRepository;
import com.kraken.repositories.IntegrationConnectionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock
    private ExportAuditLogRepository exportAuditLogRepository;

    @Mock
    private IntegrationConnectionRepository integrationConnectionRepository;

    @InjectMocks
    private AuditLogService auditLogService;

    @Test
    void repository_doesNotDeclare_deleteById() {
        boolean hasDeleteById = Arrays.stream(ExportAuditLogRepository.class.getDeclaredMethods())
            .anyMatch(method -> method.getName().equals("deleteById"));

        assertEquals(false, hasDeleteById);
    }

    @Test
    void repository_doesNotDeclare_deleteAll() {
        boolean hasDeleteAll = Arrays.stream(ExportAuditLogRepository.class.getDeclaredMethods())
            .anyMatch(method -> method.getName().equals("deleteAll"));

        assertEquals(false, hasDeleteAll);
    }

    @Test
    void repository_doesNotDeclare_anyUpdateMethod() {
        boolean hasUpdateMethods = Arrays.stream(ExportAuditLogRepository.class.getDeclaredMethods())
            .anyMatch(method -> method.getName().toLowerCase().startsWith("update"));

        assertEquals(false, hasUpdateMethods);
    }

    @Test
    void insertLog_makesExactlyOneInsert_noUpdate() {
        IntegrationConnection connection = IntegrationConnection.builder().id("conn-1").build();
        when(integrationConnectionRepository.findById("conn-1")).thenReturn(Optional.of(connection));

        ExportAuditLog persisted = ExportAuditLog.builder().id("log-1").executionBatchId("batch-1").build();
        when(exportAuditLogRepository.save(org.mockito.ArgumentMatchers.any(ExportAuditLog.class))).thenReturn(persisted);

        ExportAuditLog result = auditLogService.insertLog(
            "batch-1",
            "user-1",
            "org-1",
            "conn-1",
            "Sprint 9",
            10,
            9,
            1,
            "PARTIAL",
            "EXPORT_ERROR"
        );

        assertSame(persisted, result);

        ArgumentCaptor<ExportAuditLog> captor = ArgumentCaptor.forClass(ExportAuditLog.class);
        verify(exportAuditLogRepository, times(1)).save(captor.capture());

        ExportAuditLog inserted = captor.getValue();
        assertEquals("batch-1", inserted.getExecutionBatchId());
        assertEquals("user-1", inserted.getUserId());
        assertEquals("org-1", inserted.getOrganizationId());
        assertEquals("Sprint 9", inserted.getSprintOrFolder());
        assertEquals(10, inserted.getCasesCount());
        assertEquals(9, inserted.getCasesSuccess());
        assertEquals(1, inserted.getCasesFailed());
        assertEquals("PARTIAL", inserted.getOperationStatus());
        assertEquals("EXPORT_ERROR", inserted.getErrorCode());
        assertSame(connection, inserted.getConnection());
        verify(exportAuditLogRepository, never()).findByExecutionBatchId(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void findByOrgId_usesStatusFilterWhenProvided() {
        PageRequest pageable = PageRequest.of(0, 20);
        Page<ExportAuditLog> expected = new PageImpl<>(List.of());
        when(exportAuditLogRepository.findByFilters("org-1", "FAILED", null, null, null, pageable))
            .thenReturn(expected);

        Page<ExportAuditLog> result = auditLogService.findByOrgId(
            "org-1",
            new AuditLogService.AuditLogFilters("FAILED", null, null, null),
            pageable
        );

        assertSame(expected, result);
    }

    @Test
    void findByOrgId_usesDateRangeWhenProvided() {
        PageRequest pageable = PageRequest.of(0, 20);
        LocalDateTime from = LocalDateTime.now().minusDays(1);
        LocalDateTime to = LocalDateTime.now();
        Page<ExportAuditLog> expected = new PageImpl<>(List.of());

        when(exportAuditLogRepository.findByFilters("org-1", null, null, from, to, pageable)).thenReturn(expected);

        Page<ExportAuditLog> result = auditLogService.findByOrgId(
            "org-1",
            new AuditLogService.AuditLogFilters(null, null, from, to),
            pageable
        );

        assertSame(expected, result);
    }
}
