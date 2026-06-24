package com.kraken.integration.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.kraken.config.TestCacheConfig;
import com.kraken.enums.Permission;
import com.kraken.models.IntegrationConnection;
import com.kraken.models.LibraryApplication;
import com.kraken.models.Organization;
import com.kraken.models.Role;
import com.kraken.models.TestCase;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.repositories.IntegrationConnectionRepository;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.repositories.OrganizationRepository;
import com.kraken.repositories.PermissionRepository;
import com.kraken.repositories.RoleRepository;
import com.kraken.repositories.TestCaseRepository;
import com.kraken.repositories.UserOrganizationRepository;
import com.kraken.repositories.UserRepository;
import com.kraken.services.v1.CredentialService;
import com.kraken.utilities.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
// import org.testcontainers.containers.MySQLContainer;
// import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@org.springframework.test.context.ActiveProfiles("test")
@AutoConfigureMockMvc
@Import({Feature06IntegrationTestConfig.class, TestCacheConfig.class})
public abstract class AbstractFeature06IntegrationTest {

    protected static final WireMockServer WIRE_MOCK = new WireMockServer(
        WireMockConfiguration.options().dynamicPort().dynamicHttpsPort()
    );

    static {
        WIRE_MOCK.start();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JwtUtil jwtUtil;

    @Autowired
    protected CredentialService credentialService;

    @Autowired
    protected IntegrationConnectionRepository integrationConnectionRepository;

    @Autowired
    protected OrganizationRepository organizationRepository;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected UserOrganizationRepository userOrganizationRepository;

    @Autowired
    protected RoleRepository roleRepository;

    @Autowired
    protected PermissionRepository permissionRepository;

    @Autowired
    protected LibraryApplicationRepository libraryApplicationRepository;

    @Autowired
    protected TestCaseRepository testCaseRepository;

    @org.junit.jupiter.api.BeforeEach
    void resetWireMock() {
        WIRE_MOCK.resetAll();
    }

    protected TestActor createActor(Permission... permissions) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        Organization organization = organizationRepository.save(Organization.builder()
            .name("FEAT06 Org " + suffix)
            .slug("feat06-org-" + suffix)
            .description("Integration tests")
            .active(1)
            .build());

        return createActorInOrganization(organization, permissions);
    }

    protected TestActor createActorInOrganization(Organization organization, Permission... permissions) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        Set<com.kraken.models.Permission> permissionEntities = new HashSet<>();
        for (Permission permission : permissions) {
            permissionEntities.add(permissionRepository.findByCode(permission.name())
                .orElseGet(() -> permissionRepository.save(com.kraken.models.Permission.builder()
                    .code(permission.name())
                    .name(permission.name())
                    .description("Created by integration test")
                    .build())));
        }

        Role role = roleRepository.save(Role.builder()
            .name("ROLE_FEAT06_" + suffix)
            .description("Integration test role")
            .permissions(permissionEntities)
            .build());

        User user = userRepository.save(User.builder()
            .username("feat06_" + suffix)
            .email("feat06_" + suffix + "@example.com")
            .password("test-password")
            .tokenVersion(0)
            .accountVerified(true)
            .active(true)
            .roles(new HashSet<>(Set.of(role)))
            .build());

        userOrganizationRepository.save(UserOrganization.builder()
            .user(user)
            .organization(organization)
            .isDefault(true)
            .build());

        String token = jwtUtil.generateToken(user.getEmail(), role.getName(), user.getTokenVersion());
        return new TestActor(token, user, organization);
    }

    protected IntegrationConnection createJiraConnection(TestActor actor, String environment, String secret) {
        CredentialService.EncryptionResult encrypted = credentialService.encrypt(secret);
        return integrationConnectionRepository.saveAndFlush(IntegrationConnection.builder()
            .organizationId(actor.organization().getId())
            .provider("jira")
            .baseUrl(providerBaseUrl())
            .project("SQAi Project")
            .projectKey("SQAI")
            .environment(environment)
            .email("jira@example.com")
            .credentialType("api_token")
            .encryptedSecret(encrypted.encryptedSecret())
            .iv(encrypted.iv())
            .status("enabled")
            .createdBy(actor.user().getId())
            .build());
    }

    protected LibraryApplication createLibraryApplication(TestActor actor) {
        return libraryApplicationRepository.save(LibraryApplication.builder()
            .name("Library App " + UUID.randomUUID().toString().substring(0, 8))
            .organizationId(actor.organization().getId())
            .active(true)
            .build());
    }

    protected TestCase createReadyExportableCase(TestActor actor, LibraryApplication libraryApplication, String titleSuffix) {
        String caseId = UUID.randomUUID().toString();
        return testCaseRepository.save(TestCase.builder()
            .randomId(caseId)
            .testAutomationId(caseId)
            .attributes("{\"title\":\"Case " + titleSuffix + "\",\"description\":\"Description " + titleSuffix + "\",\"expected_result\":\"Expected " + titleSuffix + "\"}")
            .steps("[{\"action\":\"Open screen\",\"expected_result\":\"Loads correctly\"}]")
            .createdBy(actor.user())
            .libraryApplication(libraryApplication)
            .validationStatus("APPROVED")
            .moduleType("TEST_GENERATOR")
            .isReady(true)
            .locked(false)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .build());
    }

    protected MockHttpServletRequestBuilder authenticatedPost(String url, String token, Object body) throws Exception {
        return post(url)
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsBytes(body));
    }

    protected MockHttpServletRequestBuilder authenticatedPatch(String url, String token, Object body) throws Exception {
        return patch(url)
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsBytes(body));
    }

    protected String providerBaseUrl() {
        return "https://localhost:" + WIRE_MOCK.httpsPort();
    }

    protected List<IntegrationConnection> findConnectionsByOrg(String organizationId) {
        return integrationConnectionRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId);
    }

    protected record TestActor(String token, User user, Organization organization) {
    }
}