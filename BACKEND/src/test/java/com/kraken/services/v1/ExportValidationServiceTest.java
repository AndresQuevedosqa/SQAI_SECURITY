package com.kraken.services.v1;

import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.dto.responses.v1.ValidationResult;
import com.kraken.enums.Permission;
import com.kraken.exceptions.IllegalOperationException;
import com.kraken.models.*;
import com.kraken.repositories.IntegrationConnectionRepository;
import com.kraken.utilities.SecurityUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExportValidationServiceTest {

    @Mock
    private AclService aclService;
    @Mock
    private SecurityUtils securityUtils;
    @Mock
    private IntegrationConnectionRepository integrationConnectionRepository;


    private ExportValidationService exportValidationService;

    private static final String ORG_ID = "org-1";

    @BeforeEach
    void setUp() {
        exportValidationService = new ExportValidationService(
            aclService,
            securityUtils,
            integrationConnectionRepository
        );
    }

    @Test
    void validate_rejectsWithoutPermissionExternalIntegrations() {
        when(aclService.hasPermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> exportValidationService.validate(baseRequest()));
        assertEquals(403, ex.getStatusCode().value());
    }

    @Test
    void validate_rejectsWithoutPermissionTestCaseGeneratorProcess() {
        when(aclService.hasPermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)).thenReturn(true);
        when(aclService.hasPermission(Permission.TEST_CASE_GENERATOR_PROCESS)).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> exportValidationService.validate(baseRequest()));
        assertEquals(403, ex.getStatusCode().value());
    }

    @Test
    void validate_rejectsBatchAbove100() {
        when(aclService.hasPermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)).thenReturn(true);
        when(aclService.hasPermission(Permission.TEST_CASE_GENERATOR_PROCESS)).thenReturn(true);

        ExportTestCasesRequestDTO req = baseRequest();
        req.setCases(java.util.stream.IntStream.rangeClosed(1, 101)
            .mapToObj(i -> new ExportTestCasesRequestDTO.ExportCasePayloadDTO(String.valueOf(i), "Case " + i, "Case " + i))
            .toList());

        assertThrows(IllegalOperationException.class, () -> exportValidationService.validate(req));
    }

    @Test
    void validate_rejectsBatchOf0Cases() {
        when(aclService.hasPermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)).thenReturn(true);
        when(aclService.hasPermission(Permission.TEST_CASE_GENERATOR_PROCESS)).thenReturn(true);

        ExportTestCasesRequestDTO req = baseRequest();
        req.setCases(List.of());

        assertThrows(IllegalOperationException.class, () -> exportValidationService.validate(req));
    }

    @Test
    void validate_rejectsDisabledConnection() {
        when(aclService.hasPermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)).thenReturn(true);
        when(aclService.hasPermission(Permission.TEST_CASE_GENERATOR_PROCESS)).thenReturn(true);
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildUserWithDefaultOrg());

        IntegrationConnection conn = IntegrationConnection.builder().id("conn").organizationId(ORG_ID).status("disabled").build();
        when(integrationConnectionRepository.findByIdAndOrganizationId("conn", ORG_ID)).thenReturn(Optional.of(conn));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> exportValidationService.validate(baseRequest()));
        assertEquals(404, ex.getStatusCode().value());
    }

    @Test
    void validate_succeedsWithValidRequest() {
        when(aclService.hasPermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)).thenReturn(true);
        when(aclService.hasPermission(Permission.TEST_CASE_GENERATOR_PROCESS)).thenReturn(true);
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildUserWithDefaultOrg());

        IntegrationConnection conn = IntegrationConnection.builder().id("conn").organizationId(ORG_ID).status("enabled").build();
        when(integrationConnectionRepository.findByIdAndOrganizationId("conn", ORG_ID)).thenReturn(Optional.of(conn));

        ValidationResult result = exportValidationService.validate(baseRequest());
        assertTrue(result.valid());
        assertEquals("OK", result.message());
        assertEquals(ORG_ID, result.organizationId());
    }

    @Test
    void validate_organizationId_alwaysFromJWT() {
        when(aclService.hasPermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)).thenReturn(true);
        when(aclService.hasPermission(Permission.TEST_CASE_GENERATOR_PROCESS)).thenReturn(true);
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildUserWithDefaultOrg());

        IntegrationConnection conn = IntegrationConnection.builder().id("conn").organizationId(ORG_ID).status("enabled").build();
        when(integrationConnectionRepository.findByIdAndOrganizationId("conn", ORG_ID)).thenReturn(Optional.of(conn));

        ValidationResult result = exportValidationService.validate(baseRequest());

        assertEquals(ORG_ID, result.organizationId());
        verify(integrationConnectionRepository).findByIdAndOrganizationId("conn", ORG_ID);
        verify(integrationConnectionRepository, never()).findByIdAndOrganizationId(eq("conn"), argThat(orgId -> !ORG_ID.equals(orgId)));
    }

    private static ExportTestCasesRequestDTO baseRequest() {
        ExportTestCasesRequestDTO req = new ExportTestCasesRequestDTO();
        req.setConnectionId("conn");
        req.setSprintOrFolder("Sprint 1");
        req.setCases(List.of(new ExportTestCasesRequestDTO.ExportCasePayloadDTO("1", "Case 1", "Case 1")));
        return req;
    }

    private static User buildUserWithDefaultOrg() {
        Organization org = Organization.builder().id(ORG_ID).name("Org").slug("org").active(1).build();
        User user = User.builder().id("u1").username("admin").email("admin@test.com").password("x").build();
        UserOrganization relation = UserOrganization.builder().user(user).organization(org).isDefault(true).build();
        user.setOrganizations(new HashSet<>());
        user.getOrganizations().add(relation);
        return user;
    }
}
