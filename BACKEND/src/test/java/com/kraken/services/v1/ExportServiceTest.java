package com.kraken.services.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.projections.ExportHistoryProjection;
import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.dto.requests.v1.RetryExportRequestDTO;
import com.kraken.dto.responses.v1.ExportBatchResponseDTO;
import com.kraken.dto.responses.v1.ExportCaseResultResponseDTO;
import com.kraken.dto.responses.v1.ExportStatusResponseDTO;
import com.kraken.dto.responses.v1.ValidationResult;
import com.kraken.enums.ProviderEnum;
import com.kraken.exceptions.ProviderUnavailableException;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.ExportAuditLog;
import com.kraken.models.IntegrationConnection;
import com.kraken.models.TestCase;
import com.kraken.models.TestCaseExport;
import com.kraken.repositories.ExportAuditLogRepository;
import com.kraken.repositories.IntegrationConnectionRepository;
import com.kraken.repositories.TestCaseExportRepository;
import com.kraken.repositories.TestCaseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExportServiceTest {

    @Mock private ExportValidationService exportValidationService;
    @Mock private IntegrationConnectionRepository integrationConnectionRepository;
    @Mock private TestCaseRepository testCaseRepository;
    @Mock private TestCaseExportRepository testCaseExportRepository;
    @Mock private ExportAuditLogRepository exportAuditLogRepository;
    @Mock private CredentialService credentialService;
    @Mock private DestinationValidationService destinationValidationService;
    @Mock private ProviderAdapterFactory providerAdapterFactory;
    @Mock private AuditLogService auditLogService;
    @Mock private ExportNotificationService exportNotificationService;
    @Mock private ExportRecordService exportRecordService;
    @Mock private IProviderAdapter mockAdapter;
    @Mock private ObjectMapper objectMapper;


    private ExportService exportService;

    private static final String ORG_ID = "org-1";
    private static final String USER_ID = "user-1";
    private static final String CONN_ID = "conn-1";


    @BeforeEach
    void setUp() throws Exception {
        exportService = new ExportService(
            exportValidationService,
            integrationConnectionRepository,
            testCaseRepository,
            testCaseExportRepository,
            exportAuditLogRepository,
            credentialService,
            destinationValidationService,
            providerAdapterFactory,
            auditLogService,
            exportNotificationService,
            exportRecordService,
            objectMapper
        );
        setField("concurrency", 5);
        setField("timeoutPerCaseSeconds", 5);
        setField("totalTimeoutMinutes", 1);
    }

    private void setField(String name, int value) throws Exception {
        Field f = ExportService.class.getDeclaredField(name);
        f.setAccessible(true);
        f.setInt(exportService, value);
    }

    private void setBooleanField(String name, boolean value) throws Exception {
        Field f = ExportService.class.getDeclaredField(name);
        f.setAccessible(true);
        f.setBoolean(exportService, value);
    }

    private void stubObjectMapper() throws Exception {
        org.mockito.Mockito.lenient().when(objectMapper.writeValueAsString(any())).thenReturn("{\"title\":\"Case\"}");
    }

    // ── UT-09: all success → SUCCESS ────────────────────────────────────

    @Test
    void executeExport_allSuccess_returnsBatchStatusSuccess() throws Exception {
        ExportTestCasesRequestDTO request = buildRequest(List.of("1", "2"));
        IntegrationConnection connection = buildConnection("jira");

        stubObjectMapper();
        stubBase(request, connection);
        // Mock testCaseRepository para devolver los casos esperados
        TestCase tc1 = TestCase.builder().testAutomationId("1").attributes("{}" ).steps("[]").build();
        TestCase tc2 = TestCase.builder().testAutomationId("2").attributes("{}" ).steps("[]").build();
        org.mockito.Mockito.lenient().when(testCaseRepository.findAllByIdsAndOrgId(any(), eq(ORG_ID))).thenReturn(List.of(tc1, tc2));
        when(providerAdapterFactory.get(ProviderEnum.JIRA)).thenReturn(mockAdapter);
        when(mockAdapter.export(any(), any(), any(), any(), any(), any()))
            .thenReturn(new ExportResult("EXPORTED", "PRJ-1", "https://jira/1", null, null, null));

        ExportBatchResponseDTO result = exportService.executeExport(request, USER_ID, ORG_ID);

        assertEquals(2, result.casesCount());
        assertEquals(2, result.casesSuccess());
        assertEquals(0, result.casesFailed());
        result.results().forEach(r -> assertEquals("EXPORTED", r.status()));
        verify(auditLogService).insertLog(anyString(), eq(USER_ID), eq(ORG_ID), eq(CONN_ID),
            eq("Sprint 1"), eq(2), eq(2), eq(0), eq("SUCCESS"), isNull());
    }

    // ── UT-10: partial → PARTIAL ─────────────────────────────────────────

    @Test
    void executeExport_partial_returnsBatchStatusPartial() throws Exception {
        ExportTestCasesRequestDTO request = buildRequest(List.of("1", "2"));
        IntegrationConnection connection = buildConnection("jira");

        stubObjectMapper();
        stubBase(request, connection);
        // Mock testCaseRepository para devolver los casos esperados
        TestCase tc1 = TestCase.builder().testAutomationId("1").attributes("{}" ).steps("[]").build();
        TestCase tc2 = TestCase.builder().testAutomationId("2").attributes("{}" ).steps("[]").build();
        org.mockito.Mockito.lenient().when(testCaseRepository.findAllByIdsAndOrgId(any(), eq(ORG_ID))).thenReturn(List.of(tc1, tc2));
        when(providerAdapterFactory.get(ProviderEnum.JIRA)).thenReturn(mockAdapter);

        when(mockAdapter.export(any(), any(), any(), any(), any(), any()))
            .thenReturn(new ExportResult("EXPORTED", "PRJ-1", "https://jira/1", null, null, null))
            .thenReturn(new ExportResult("EXPORT_ERROR", null, null, "bad_request", null, null));

        ExportBatchResponseDTO result = exportService.executeExport(request, USER_ID, ORG_ID);

        assertEquals(1, result.casesSuccess());
        assertEquals(1, result.casesFailed());
        verify(auditLogService).insertLog(anyString(), any(), any(), any(), any(),
            eq(2), eq(1), eq(1), eq("PARTIAL"), isNull());
    }

    // ── UT-11: all fail → FAILED ─────────────────────────────────────────

    @Test
    void executeExport_allFail_returnsBatchStatusFailed() throws Exception {
        ExportTestCasesRequestDTO request = buildRequest(List.of("1"));
        IntegrationConnection connection = buildConnection("azure_devops");

        stubObjectMapper();
        stubBase(request, connection);
        // Mock testCaseRepository para devolver el caso esperado
        TestCase tc1 = TestCase.builder().testAutomationId("1").attributes("{}" ).steps("[]").build();
        org.mockito.Mockito.lenient().when(testCaseRepository.findAllByIdsAndOrgId(any(), eq(ORG_ID))).thenReturn(List.of(tc1));
        when(providerAdapterFactory.get(ProviderEnum.AZURE_DEVOPS)).thenReturn(mockAdapter);
        when(mockAdapter.export(any(), any(), any(), any(), any(), any()))
            .thenReturn(new ExportResult("EXPORT_ERROR", null, null, "bad_request", null, null));

        ExportBatchResponseDTO result = exportService.executeExport(request, USER_ID, ORG_ID);

        assertEquals(0, result.casesSuccess());
        assertEquals(1, result.casesFailed());
        verify(auditLogService).insertLog(anyString(), any(), any(), any(), any(),
            eq(1), eq(0), eq(1), eq("FAILED"), isNull());
    }

    // ── UT-12: 401 → admin notificado exactamente UNA VEZ ────────────────

    @Test
    void executeExport_authFailure_notifiesAdminOnce() throws Exception {
        ExportTestCasesRequestDTO request = buildRequest(List.of("1", "2", "3"));
        IntegrationConnection connection = buildConnection("jira");

        stubObjectMapper();
        stubBase(request, connection);
        // Mock testCaseRepository para devolver los casos esperados
        TestCase tc1 = TestCase.builder().testAutomationId("1").attributes("{}" ).steps("[]").build();
        TestCase tc2 = TestCase.builder().testAutomationId("2").attributes("{}" ).steps("[]").build();
        TestCase tc3 = TestCase.builder().testAutomationId("3").attributes("{}" ).steps("[]").build();
        org.mockito.Mockito.lenient().when(testCaseRepository.findAllByIdsAndOrgId(any(), eq(ORG_ID))).thenReturn(List.of(tc1, tc2, tc3));
        when(providerAdapterFactory.get(ProviderEnum.JIRA)).thenReturn(mockAdapter);
        when(mockAdapter.export(any(), any(), any(), any(), any(), any()))
            .thenReturn(new ExportResult("EXPORT_FAILED_AUTH", null, null, "auth_failed", null, null));

        ExportBatchResponseDTO result = exportService.executeExport(request, USER_ID, ORG_ID);

        // All cases get EXPORT_ERROR
        result.results().forEach(r -> assertEquals("EXPORT_ERROR", r.status()));

        // Admin notified exactly once despite multiple 401s [H-16]
        verify(exportNotificationService, times(1)).notifyAdmin(eq(ORG_ID), eq(CONN_ID));
    }
    @Test
    void executeExport_authFailure_notifyAdminException_doesNotPropagate() throws Exception {
        ExportTestCasesRequestDTO request = buildRequest(List.of("1", "2"));
        IntegrationConnection connection = buildConnection("jira");

        stubObjectMapper();
        stubBase(request, connection);
        // Mock testCaseRepository para devolver los casos esperados
        TestCase tc1 = TestCase.builder().testAutomationId("1").attributes("{}" ).steps("[]").build();
        TestCase tc2 = TestCase.builder().testAutomationId("2").attributes("{}" ).steps("[]").build();
        org.mockito.Mockito.lenient().when(testCaseRepository.findAllByIdsAndOrgId(any(), eq(ORG_ID))).thenReturn(List.of(tc1, tc2));
        when(providerAdapterFactory.get(ProviderEnum.JIRA)).thenReturn(mockAdapter);
        when(mockAdapter.export(any(), any(), any(), any(), any(), any()))
            .thenReturn(new ExportResult("EXPORT_FAILED_AUTH", null, null, "auth_failed", null, null));
        doThrow(new RuntimeException("notification failure")).when(exportNotificationService)
            .notifyAdmin(eq(ORG_ID), eq(CONN_ID));
        assertDoesNotThrow(() -> exportService.executeExport(request, USER_ID, ORG_ID));
        verify(exportNotificationService, times(1)).notifyAdmin(eq(ORG_ID), eq(CONN_ID));
    }

    @Test
    void executeExport_timeout_retriedOnce_thenExportError() throws Exception {
        ExportTestCasesRequestDTO request = buildRequest(List.of("1"));
        IntegrationConnection connection = buildConnection("jira");

        stubObjectMapper();
        setBooleanField("retryOnTimeout", true);
        stubBase(request, connection);
        // Mock para devolver un test case para el ID usado
        TestCase tc = TestCase.builder().testAutomationId("1").attributes("{}" ).steps("[]").build();
        org.mockito.Mockito.lenient().when(testCaseRepository.findAllByIdsAndOrgId(any(), eq(ORG_ID))).thenReturn(List.of(tc));
        when(providerAdapterFactory.get(ProviderEnum.JIRA)).thenReturn(mockAdapter);
        when(mockAdapter.export(any(), any(), any(), any(), any(), any()))
            .thenReturn(new ExportResult("EXPORT_ERROR", null, null, "timeout", null, null))
            .thenReturn(new ExportResult("EXPORT_ERROR", null, null, "timeout", null, null));

        ExportBatchResponseDTO result = exportService.executeExport(request, USER_ID, ORG_ID);

        assertEquals(1, result.casesCount());
        assertEquals(0, result.casesSuccess());
        assertEquals(1, result.casesFailed());
        assertEquals("FAILED", result.operationStatus());
        assertEquals("EXPORT_ERROR", result.results().get(0).status());
        assertEquals("timeout", result.results().get(0).errorDetail());
        verify(mockAdapter, times(2)).export(any(), any(), any(), any(), any(), any());
    }

    // ── UT-41: retryExport success → calls saveExported ────────────────────

    @Test
    void retryExport_success_callsSaveExported() {
        RetryExportRequestDTO retryRequest = new RetryExportRequestDTO();
        retryRequest.setExecutionBatchId("batch-1");
        retryRequest.setTestAutomationId("10");

        IntegrationConnection connection = buildConnection("azure_devops");

        TestCaseExport prevRecord = TestCaseExport.builder()
            .exportStatus("EXPORT_ERROR")
            .sprintOrFolder("Iteration 1")
            .build();
        setField(prevRecord, "connection", connection);

        ExportAuditLog batch = ExportAuditLog.builder()
            .executionBatchId("batch-1")
            .organizationId(ORG_ID)
            .build();

        when(exportAuditLogRepository.findByExecutionBatchId("batch-1")).thenReturn(Optional.of(batch));
        when(testCaseExportRepository.findByExecutionBatchIdAndOrganizationId("batch-1", ORG_ID))
            .thenReturn(List.of(prevRecord));
        when(credentialService.decrypt(any(), any())).thenReturn("pat-token");
        when(providerAdapterFactory.get(ProviderEnum.AZURE_DEVOPS)).thenReturn(mockAdapter);
        when(mockAdapter.export(any(), any(), any(), any(), any(), any()))
            .thenReturn(new ExportResult("EXPORTED", "901", "https://ado/901", null, null, null));
        when(exportRecordService.saveExported(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn("new-export-id");

        ExportCaseResultResponseDTO result = exportService.retryExport("10", retryRequest, USER_ID, ORG_ID);

        assertEquals("EXPORTED", result.status());
        assertEquals("901", result.externalId());
        verify(exportRecordService).saveExported(any(), eq(connection),
            eq("batch-1"), eq("Iteration 1"), eq(USER_ID), eq(ORG_ID), eq("10"));
    }

    @Test
    void getExportHistory_withoutQualityPermission_filtersByExportedBy() {
        ExportHistoryProjection proj = buildProjection("exp-1", 10L, "conn-1", "jira", "MyProject", "qa",
            "Sprint 1", "EXT-1", "http://x", "EXPORTED", null, java.time.LocalDateTime.now(), "batch-1");

        when(testCaseExportRepository.findHistoryByOrganizationIdAndExportedBy(eq(ORG_ID), eq(USER_ID), any()))
            .thenReturn(new PageImpl<>(List.of(proj), PageRequest.of(0, 20), 1));

        Page<?> result = exportService.getExportHistory(ORG_ID, USER_ID, false, 0, 20);

        assertEquals(1, result.getTotalElements());
        verify(testCaseExportRepository).findHistoryByOrganizationIdAndExportedBy(eq(ORG_ID), eq(USER_ID), any());
        verify(testCaseExportRepository, never()).findHistoryByOrganizationId(any(), any());
    }

    @Test
    void getExportHistory_withQualityPermission_returnsWholeOrganization() {
        ExportHistoryProjection proj2 = buildProjection("exp-2", 11L, "conn-1", "jira", "MyProject", "qa",
            "Sprint 2", "EXT-2", "http://y", "EXPORTED", null, java.time.LocalDateTime.now(), "batch-2");

        when(testCaseExportRepository.findHistoryByOrganizationId(eq(ORG_ID), any()))
            .thenReturn(new PageImpl<>(List.of(proj2), PageRequest.of(0, 20), 1));

        Page<?> result = exportService.getExportHistory(ORG_ID, USER_ID, true, 0, 20);

        assertEquals(1, result.getTotalElements());
        verify(testCaseExportRepository).findHistoryByOrganizationId(eq(ORG_ID), any());
        verify(testCaseExportRepository, never()).findHistoryByOrganizationIdAndExportedBy(any(), any(), any());
    }

    @Test
    void getExportStatus_enforcesOrganizationScope() {
        org.mockito.Mockito.lenient().when(testCaseRepository.findAllByIdsAndOrgId(List.of("99"), ORG_ID)).thenReturn(List.of());

        assertThrows(ResourceNotFoundException.class,
            () -> exportService.getExportStatus("99", ORG_ID, 0, 20));
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private void stubCommon(ExportTestCasesRequestDTO request, IntegrationConnection connection) {
        stubBase(request, connection);
        TestCase tc1 = TestCase.builder().testAutomationId("1").attributes("{}" ).steps("[]").build();
        TestCase tc2 = TestCase.builder().testAutomationId("2").attributes("{}" ).steps("[]").build();
        when(testCaseRepository.findAllByIdsAndOrgId(any(), eq(ORG_ID))).thenReturn(List.of(tc1, tc2));
        when(providerAdapterFactory.get(ProviderEnum.JIRA)).thenReturn(mockAdapter);
    }

    private void stubBase(ExportTestCasesRequestDTO request, IntegrationConnection connection) {
        org.mockito.Mockito.lenient().when(exportValidationService.validate(request)).thenReturn(
            ValidationResult.ok(ORG_ID, CONN_ID, request.getCases() != null ? request.getCases().size() : 0));
        org.mockito.Mockito.lenient().when(integrationConnectionRepository.findByIdAndOrganizationId(CONN_ID, ORG_ID))
            .thenReturn(Optional.of(connection));
        org.mockito.Mockito.lenient().when(credentialService.decrypt(any(), any())).thenReturn("api-token");
        org.mockito.Mockito.lenient().doNothing().when(destinationValidationService).validateDestination(any(), any(), any());
    }

    private IntegrationConnection buildConnection(String provider) {
        return IntegrationConnection.builder()
            .id(CONN_ID)
            .organizationId(ORG_ID)
            .provider(provider)
            .baseUrl("https://provider.example.com")
            .project("MyProject")
            .projectKey("PRJ")
            .environment("qa")
            .email("qa@example.com")
            .encryptedSecret("enc")
            .iv("iv")
            .status("enabled")
            .build();
    }

    private ExportTestCasesRequestDTO buildRequest(List<String> ids) {
        ExportTestCasesRequestDTO req = new ExportTestCasesRequestDTO();
        req.setConnectionId(CONN_ID);
        req.setSprintOrFolder("Sprint 1");
        List<ExportTestCasesRequestDTO.ExportCasePayloadDTO> cases = ids.stream().map(id -> {
            ExportTestCasesRequestDTO.ExportCasePayloadDTO p = new ExportTestCasesRequestDTO.ExportCasePayloadDTO();
            p.setId(id);
            p.setName("Case " + id);
            p.setDescription("Desc " + id);
            return p;
        }).toList();
        req.setCases(cases);
        return req;
    }

    private static ExportHistoryProjection buildProjection(
            String id, Long testCaseId, String connectionId, String provider,
            String project, String environment, String sprintOrFolder,
            String externalId, String externalUrl, String exportStatus,
            String errorDetail, java.time.LocalDateTime exportDate, String executionBatchId) {
        return new ExportHistoryProjection() {
            public String getId()               { return id; }
            public Long   getTestCaseId()       { return testCaseId; }
            public String getConnectionId()     { return connectionId; }
            public String getProvider()         { return provider; }
            public String getProject()          { return project; }
            public String getEnvironment()      { return environment; }
            public String getSprintOrFolder()   { return sprintOrFolder; }
            public String getExternalId()       { return externalId; }
            public String getExternalUrl()      { return externalUrl; }
            public String getExportStatus()     { return exportStatus; }
            public String getErrorDetail()      { return errorDetail; }
            public java.time.LocalDateTime getExportDate() { return exportDate; }
            public String getExecutionBatchId() { return executionBatchId; }
        };
    }

    /** Reflection helper to set fields on entities that lack setters. */
    private static void setField(Object target, String fieldName, Object value) {
        try {
            Field f = target.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            f.set(target, value);
        } catch (Exception ex) {
            throw new RuntimeException("Could not set field " + fieldName, ex);
        }
    }
}

