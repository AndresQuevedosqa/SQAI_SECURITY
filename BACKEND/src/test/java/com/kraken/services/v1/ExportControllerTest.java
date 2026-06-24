package com.kraken.services.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.controllers.v1.ExportController;
import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.dto.requests.v1.RetryExportRequestDTO;
import com.kraken.dto.requests.v1.UnlockTestCaseRequestDTO;
import com.kraken.dto.responses.v1.ExportBatchResponseDTO;
import com.kraken.dto.responses.v1.ExportCaseResultResponseDTO;
import com.kraken.models.Organization;
import com.kraken.models.Role;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.utilities.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.kraken.security.OrgAccessValidatorFactory;
import com.kraken.security.OrgAccessValidator;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExportControllerTest {

    @Mock private ExportService exportService;
    @Mock private CaseLockService caseLockService;
    @Mock private AclService aclService;
    @Mock private SecurityUtils securityUtils;

    @Mock private OrgAccessValidatorFactory orgAccessValidatorFactory;
    @Mock private OrgAccessValidator orgAccessValidator;
    @InjectMocks
    private ExportController exportController;

    private static final String USER_ID = "user-1";
    private static final String ORG_ID = "org-1";

    private User adminUser;
    private User normalUser;

    @BeforeEach
    void setup() {
        adminUser = buildUser("ADMINISTRATOR");
        normalUser = buildUser("ANALYST");
        // Restore mocks for OrgAccessValidatorFactory and OrgAccessValidator, but use lenient to avoid warnings
        lenient().when(orgAccessValidatorFactory.create()).thenReturn(orgAccessValidator);
        lenient().doNothing().when(orgAccessValidator).validate(any(), anyString());
    }

    @Test
    void exportTestCases_returnsBatchWithOperationStatus_andNoCredentialFields() throws Exception {
        ExportTestCasesRequestDTO request = new ExportTestCasesRequestDTO();
        request.setConnectionId("12345678-1234-1234-1234-123456789012");
        request.setSprintOrFolder("Sprint 1");
        request.setCases(List.of(
            new ExportTestCasesRequestDTO.ExportCasePayloadDTO("10", "Case 10", "Case 10"),
            new ExportTestCasesRequestDTO.ExportCasePayloadDTO("11", "Case 11", "Case 11")
        ));

        ExportBatchResponseDTO serviceResponse = new ExportBatchResponseDTO(
            "batch-1", 2, 1, 1, "PARTIAL",
            List.of(
                new ExportCaseResultResponseDTO("10", "EXPORTED", "TC-10", "http://x/10", null, null),
                new ExportCaseResultResponseDTO("11", "EXPORT_ERROR", null, null, "destination_no_longer_valid", null)
            )
        );

        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(adminUser);
        when(exportService.executeExport(any(), eq(USER_ID), eq(ORG_ID))).thenReturn(serviceResponse);

        // exportTestCases ahora devuelve ResponseEntity<?> (200 DTO sync | 202 JsonNode async).
        // En este test el flag export.async-enabled es false (default) -> body es el DTO.
        ExportBatchResponseDTO response = (ExportBatchResponseDTO) exportController.exportTestCases(request).getBody();

        assertNotNull(response);
        assertEquals("batch-1", response.executionBatchId());
        assertEquals("PARTIAL", response.operationStatus());
        assertEquals(2, response.results().size());

        String json = new ObjectMapper().writeValueAsString(response);
        assertFalse(json.contains("encryptedSecret"));
        assertFalse(json.contains("secret"));
        assertFalse(json.contains("email"));
    }

    @Test
    void retryExport_delegatesToServiceUsingUserAndOrgFromSecurityContext() {
        RetryExportRequestDTO request = new RetryExportRequestDTO();
        request.setExecutionBatchId("batch-1");
        request.setTestAutomationId("10"); // Already String-based, ensure DTO expects String

        ExportCaseResultResponseDTO serviceResponse =
            new ExportCaseResultResponseDTO("10", "EXPORTED", "TC-10", "http://x/10", null, null);

        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(adminUser);
        when(exportService.retryExport("10", request, USER_ID, ORG_ID)).thenReturn(serviceResponse);

        ExportCaseResultResponseDTO response = exportController.retryExport("10", request).getBody();

        assertNotNull(response);
        assertEquals("EXPORTED", response.status());
        verify(exportService).retryExport("10", request, USER_ID, ORG_ID);
    }


    @Test
    void unlockTestCase_shortReason_returnsBadRequest() {
        UnlockTestCaseRequestDTO request = new UnlockTestCaseRequestDTO();
        request.setUnlockReason("short");

        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(adminUser);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> exportController.unlockTestCase("55", request));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(caseLockService, never()).unlock(anyString(), anyString(), anyString());
    }

    @Test
    void unlockTestCase_forbiddenForNonAdmin() {
        UnlockTestCaseRequestDTO request = new UnlockTestCaseRequestDTO();
        request.setUnlockReason("valid unlock reason");

        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(normalUser);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> exportController.unlockTestCase("55", request));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(caseLockService, never()).unlock(anyString(), anyString(), anyString());
    }

    @Test
    void unlockTestCase_success_callsCaseLockService() {
        UnlockTestCaseRequestDTO request = new UnlockTestCaseRequestDTO();
        request.setUnlockReason("valid unlock reason");

        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(adminUser);

        var response = exportController.unlockTestCase("55", request).getBody();
        assertNotNull(response);
        assertEquals("55", response.id()); // Use record accessor
        assertFalse(response.locked());
        assertFalse(response.isReady());
        assertEquals(USER_ID, response.unlockedBy());
        assertEquals("valid unlock reason", response.unlockReason());
        verify(caseLockService).unlock("55", USER_ID, "valid unlock reason");
    }

    private User buildUser(String roleName) {
        Organization org = Organization.builder()
            .id(ORG_ID)
            .name("Org")
            .slug("org")
            .build();

        Role role = Role.builder().name(roleName).build();

        User user = User.builder()
            .id(USER_ID)
            .username("u")
            .email("u@example.com")
            .password("x")
            .roles(Set.of(role))
            .build();

        UserOrganization rel = UserOrganization.builder()
            .user(user)
            .organization(org)
            .isDefault(true)
            .build();

        user.setOrganizations(Set.of(rel));
        return user;
    }
}

