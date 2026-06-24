package com.kraken.services.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.requests.v1.CreateIntegrationConnectionRequestDTO;
import com.kraken.dto.responses.v1.ConnectionDestinationResponseDTO;
import com.kraken.dto.responses.v1.IntegrationConnectionResponseDTO;
import com.kraken.exceptions.ConnectionAlreadyExistsException;
import com.kraken.exceptions.InvalidCredentialsException;
import com.kraken.models.IntegrationConnection;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.repositories.IntegrationConnectionRepository;
import com.kraken.utilities.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConnectionServiceTest {

    @Mock
    private IntegrationConnectionRepository connectionRepository;

    @Mock
    private ConnectionValidationService connectionValidationService;

    @Mock
    private ProviderAdapterFactory providerAdapterFactory;

    @Mock
    private CredentialService credentialService;

    @Mock
    private SecurityUtils securityUtils;

    @InjectMocks
    private ConnectionService connectionService;

    private static final String ORG_ID = "org-1";
    private static final String USER_ID = "user-1";

    @BeforeEach
    void setUp() {
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildUserWithDefaultOrg());
    }

    @Test
    void createConnection_whenActiveExists_throwsConnectionAlreadyExistsException() {
        CreateIntegrationConnectionRequestDTO request = buildCreateRequest("https://empresa.atlassian.net");

        when(connectionRepository.findActiveByOrgAndProviderAndEnvironmentForUpdate(ORG_ID, "jira", "qa"))
            .thenReturn(Optional.of(IntegrationConnection.builder().id("existing").build()));

        assertThrows(ConnectionAlreadyExistsException.class, () -> connectionService.createConnection(request));

        verify(connectionValidationService, never()).test(any(), any(), any(), any());
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void disableThenCreateSameProviderEnvironment_succeeds() {
        IntegrationConnection existing = IntegrationConnection.builder()
            .id("conn-1")
            .organizationId(ORG_ID)
            .provider("jira")
            .environment("qa")
            .status("enabled")
            .baseUrl("https://empresa.atlassian.net")
            .project("QA")
            .credentialType("api_token")
            .encryptedSecret("enc")
            .iv("iv")
            .createdBy(USER_ID)
            .build();

        when(connectionRepository.findByIdAndOrganizationId("conn-1", ORG_ID)).thenReturn(Optional.of(existing));
        when(connectionRepository.save(existing)).thenReturn(existing);

        IntegrationConnectionResponseDTO disabled = connectionService.updateStatus("conn-1", "disabled");
        assertEquals("disabled", disabled.status());

        CreateIntegrationConnectionRequestDTO createRequest = buildCreateRequest("https://empresa.atlassian.net");
        when(connectionRepository.findActiveByOrgAndProviderAndEnvironmentForUpdate(ORG_ID, "jira", "qa"))
            .thenReturn(Optional.empty());
        when(connectionValidationService.test("jira", "https://empresa.atlassian.net", "secret-token", "admin@empresa.com"))
            .thenReturn(new com.kraken.dto.responses.v1.ConnectionTestResult(true, ConnectionValidationService.MESSAGE_SUCCESS));
        when(credentialService.encrypt("secret-token"))
            .thenReturn(new CredentialService.EncryptionResult("enc-new", "iv-new"));

        IntegrationConnection saved = IntegrationConnection.builder()
            .id("conn-2")
            .organizationId(ORG_ID)
            .provider("jira")
            .environment("qa")
            .status("enabled")
            .baseUrl("https://empresa.atlassian.net")
            .project("QA")
            .projectKey("SQAI")
            .email("admin@empresa.com")
            .credentialType("api_token")
            .encryptedSecret("enc-new")
            .iv("iv-new")
            .createdBy(USER_ID)
            .build();

        when(connectionRepository.save(any(IntegrationConnection.class))).thenReturn(saved);

        IntegrationConnectionResponseDTO created = connectionService.createConnection(createRequest);
        assertEquals("conn-2", created.id());
        assertEquals("enabled", created.status());
    }

    @Test
    void createConnection_normalizesTrailingSlashBeforeSave() {
        CreateIntegrationConnectionRequestDTO request = buildCreateRequest("https://empresa.atlassian.net/");

        when(connectionRepository.findActiveByOrgAndProviderAndEnvironmentForUpdate(ORG_ID, "jira", "qa"))
            .thenReturn(Optional.empty());
        when(connectionValidationService.test("jira", "https://empresa.atlassian.net", "secret-token", "admin@empresa.com"))
            .thenReturn(new com.kraken.dto.responses.v1.ConnectionTestResult(true, ConnectionValidationService.MESSAGE_SUCCESS));
        when(credentialService.encrypt("secret-token"))
            .thenReturn(new CredentialService.EncryptionResult("enc", "iv"));

        IntegrationConnection persisted = IntegrationConnection.builder()
            .id("conn-3")
            .organizationId(ORG_ID)
            .provider("jira")
            .environment("qa")
            .status("enabled")
            .baseUrl("https://empresa.atlassian.net")
            .project("QA")
            .projectKey("SQAI")
            .email("admin@empresa.com")
            .credentialType("api_token")
            .encryptedSecret("enc")
            .iv("iv")
            .createdBy(USER_ID)
            .build();

        when(connectionRepository.save(any(IntegrationConnection.class))).thenReturn(persisted);

        connectionService.createConnection(request);

        ArgumentCaptor<IntegrationConnection> captor = ArgumentCaptor.forClass(IntegrationConnection.class);
        verify(connectionRepository).save(captor.capture());
        assertEquals("https://empresa.atlassian.net", captor.getValue().getBaseUrl());
    }

    @Test
    void createConnection_encryptsSecret_beforePersisting() {
        CreateIntegrationConnectionRequestDTO request = buildCreateRequest("https://empresa.atlassian.net");

        when(connectionRepository.findActiveByOrgAndProviderAndEnvironmentForUpdate(ORG_ID, "jira", "qa"))
            .thenReturn(Optional.empty());
        when(connectionValidationService.test("jira", "https://empresa.atlassian.net", "secret-token", "admin@empresa.com"))
            .thenReturn(new com.kraken.dto.responses.v1.ConnectionTestResult(true, ConnectionValidationService.MESSAGE_SUCCESS));
        when(credentialService.encrypt("secret-token"))
            .thenReturn(new CredentialService.EncryptionResult("enc-secret", "iv-secret"));

        IntegrationConnection persisted = IntegrationConnection.builder()
            .id("conn-4")
            .organizationId(ORG_ID)
            .provider("jira")
            .environment("qa")
            .status("enabled")
            .baseUrl("https://empresa.atlassian.net")
            .project("QA")
            .projectKey("SQAI")
            .email("admin@empresa.com")
            .credentialType("api_token")
            .encryptedSecret("enc-secret")
            .iv("iv-secret")
            .createdBy(USER_ID)
            .build();
        when(connectionRepository.save(any(IntegrationConnection.class))).thenReturn(persisted);

        connectionService.createConnection(request);

        ArgumentCaptor<IntegrationConnection> captor = ArgumentCaptor.forClass(IntegrationConnection.class);
        verify(connectionRepository).save(captor.capture());
        verify(credentialService).encrypt("secret-token");
        assertEquals("enc-secret", captor.getValue().getEncryptedSecret());
        assertEquals("iv-secret", captor.getValue().getIv());
        assertNotEquals("secret-token", captor.getValue().getEncryptedSecret());
    }

    @Test
    void createConnection_doesNotPersist_ifValidationFails() {
        CreateIntegrationConnectionRequestDTO request = buildCreateRequest("https://empresa.atlassian.net");

        when(connectionRepository.findActiveByOrgAndProviderAndEnvironmentForUpdate(ORG_ID, "jira", "qa"))
            .thenReturn(Optional.empty());
        when(connectionValidationService.test("jira", "https://empresa.atlassian.net", "secret-token", "admin@empresa.com"))
            .thenReturn(new com.kraken.dto.responses.v1.ConnectionTestResult(false, "Credenciales invalidas"));

        assertThrows(InvalidCredentialsException.class, () -> connectionService.createConnection(request));

        verify(connectionRepository, never()).save(any());
        verify(credentialService, never()).encrypt(any());
    }

    @Test
    void activeKey_isNull_whenStatusDisabled() {
        IntegrationConnection existing = IntegrationConnection.builder()
            .id("conn-5")
            .organizationId(ORG_ID)
            .provider("jira")
            .environment("qa")
            .status("enabled")
            .baseUrl("https://empresa.atlassian.net")
            .project("QA")
            .credentialType("api_token")
            .encryptedSecret("enc")
            .iv("iv")
            .createdBy(USER_ID)
            .activeKey(null)
            .build();

        when(connectionRepository.findByIdAndOrganizationId("conn-5", ORG_ID)).thenReturn(Optional.of(existing));
        when(connectionRepository.save(existing)).thenReturn(existing);

        IntegrationConnectionResponseDTO response = connectionService.updateStatus("conn-5", "disabled");

        assertEquals("disabled", response.status());
        assertNull(existing.getActiveKey());
    }

    @Test
    void createConnection_persistsEncryptedSecret_andResponseOmitsCredentialFields() throws Exception {
        CreateIntegrationConnectionRequestDTO request = buildCreateRequest("https://empresa.atlassian.net");

        when(connectionRepository.findActiveByOrgAndProviderAndEnvironmentForUpdate(ORG_ID, "jira", "qa"))
            .thenReturn(Optional.empty());
        when(connectionValidationService.test("jira", "https://empresa.atlassian.net", "secret-token", "admin@empresa.com"))
            .thenReturn(new com.kraken.dto.responses.v1.ConnectionTestResult(true, ConnectionValidationService.MESSAGE_SUCCESS));
        when(credentialService.encrypt("secret-token"))
            .thenReturn(new CredentialService.EncryptionResult("enc-it01", "iv-it01"));

        IntegrationConnection persisted = IntegrationConnection.builder()
            .id("conn-it01")
            .organizationId(ORG_ID)
            .provider("jira")
            .environment("qa")
            .status("enabled")
            .baseUrl("https://empresa.atlassian.net")
            .project("QA")
            .projectKey("SQAI")
            .email("admin@empresa.com")
            .credentialType("api_token")
            .encryptedSecret("enc-it01")
            .iv("iv-it01")
            .createdBy(USER_ID)
            .build();
        when(connectionRepository.save(any(IntegrationConnection.class))).thenReturn(persisted);

        IntegrationConnectionResponseDTO response = connectionService.createConnection(request);

        ArgumentCaptor<IntegrationConnection> captor = ArgumentCaptor.forClass(IntegrationConnection.class);
        verify(connectionRepository).save(captor.capture());
        IntegrationConnection saved = captor.getValue();
        assertNotEquals("secret-token", saved.getEncryptedSecret());
        assertNotEquals("secret-token", saved.getIv());

        String json = new ObjectMapper().writeValueAsString(response);
        assertFalse(json.contains("secret"));
        assertFalse(json.contains("encryptedSecret"));
        assertFalse(json.contains("encrypted_secret"));
        assertFalse(json.contains("\"iv\""));
        assertFalse(json.contains("active_key"));
    }

    @Test
    void getConnectionDestinations_returnsMappedProviderOptions() {
        IntegrationConnection connection = IntegrationConnection.builder()
            .id("conn-dest-1")
            .organizationId(ORG_ID)
            .provider("jira")
            .baseUrl("https://jira.example.com")
            .project("SQAI")
            .projectKey("SQAI")
            .environment("qa")
            .email("jira@example.com")
            .encryptedSecret("enc")
            .iv("iv")
            .build();

        IProviderAdapter adapter = mock(IProviderAdapter.class);

        when(connectionRepository.findByIdAndOrganizationId("conn-dest-1", ORG_ID))
            .thenReturn(Optional.of(connection));
        when(credentialService.decrypt("enc", "iv")).thenReturn("plain-secret");
        when(providerAdapterFactory.get(eq(com.kraken.enums.ProviderEnum.JIRA))).thenReturn(adapter);
        when(adapter.listDestinations(eq("https://jira.example.com"), eq("SQAI"), any(Credentials.class), anyList()))
            .thenReturn(java.util.List.of(new ProviderDestinationOption(
                "501", "Sprint 42", "Sprint 42", "sprint", "active", "Sprint 42 (active)", true
            )));

        java.util.List<ConnectionDestinationResponseDTO> response = connectionService.getConnectionDestinations("conn-dest-1", "active,future,closed");

        assertEquals(1, response.size());
        assertEquals("Sprint 42", response.get(0).name());
        assertEquals("sprint", response.get(0).type());
    }

    private static CreateIntegrationConnectionRequestDTO buildCreateRequest(String baseUrl) {
        CreateIntegrationConnectionRequestDTO request = new CreateIntegrationConnectionRequestDTO();
        request.setProvider("jira");
        request.setBaseUrl(baseUrl);
        request.setProject("QA");
        request.setProjectKey("SQAI");
        request.setEnvironment("qa");
        request.setEmail("admin@empresa.com");
        request.setCredentialType("api_token");
        request.setSecret("secret-token");
        return request;
    }

    private static User buildUserWithDefaultOrg() {
        Organization org = Organization.builder()
            .id(ORG_ID)
            .name("Org Test")
            .slug("org-test")
            .active(1)
            .build();

        User user = User.builder()
            .id(USER_ID)
            .username("admin")
            .email("admin@empresa.com")
            .password("x")
            .build();

        UserOrganization relation = UserOrganization.builder()
            .user(user)
            .organization(org)
            .isDefault(true)
            .build();

        user.setOrganizations(new HashSet<>());
        user.getOrganizations().add(relation);
        return user;
    }
}
