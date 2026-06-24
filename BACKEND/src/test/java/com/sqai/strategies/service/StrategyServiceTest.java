package com.sqai.strategies.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.exceptions.IllegalOperationException;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.utilities.SecurityUtils;
import com.sqai.strategies.dto.StrategyGenerationRequest;
import com.sqai.strategies.dto.StrategyJobResponse;
import com.sqai.strategies.dto.StrategyResponse;
import com.sqai.strategies.dto.StrategyVersionResponse;
import com.sqai.strategies.entity.Strategy;
import com.sqai.strategies.entity.StrategyGenerationJob;
import com.sqai.strategies.repository.StrategyAuditRepository;
import com.sqai.strategies.repository.StrategyGenerationJobRepository;
import com.sqai.strategies.repository.StrategyRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Field;
import java.security.Principal;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StrategyServiceTest {

    @BeforeEach
    void setUpSecurityContext() {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("user@test.com", null,
                List.of(new SimpleGrantedAuthority("ROLE_ANALYST"))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }
    @Test
    void createGenerationJob_returnsQueuedJobResponse() throws Exception {
        StrategyService service = new StrategyService();

        MessageSource messageSource = mock(MessageSource.class);
        N8nClient n8nClient = mock(N8nClient.class);
        StrategyRepository strategyRepository = mock(StrategyRepository.class);
        StrategyAuditRepository auditRepository = mock(StrategyAuditRepository.class);
        StrategyGenerationJobRepository jobRepository = mock(StrategyGenerationJobRepository.class);
        ObjectMapper objectMapper = new ObjectMapper();
        SecurityUtils securityUtils = mock(SecurityUtils.class);
        Executor executor = command -> {
        };

        setField(service, "messageSource", messageSource);
        setField(service, "n8nClient", n8nClient);
        setField(service, "strategyRepository", strategyRepository);
        setField(service, "auditRepository", auditRepository);
        setField(service, "objectMapper", objectMapper);
        setField(service, "securityUtils", securityUtils);
        setField(service, "strategyGenerationJobRepository", jobRepository);
        setField(service, "strategyTaskExecutor", executor);

        when(messageSource.getMessage(anyString(), any(), any(Locale.class))).thenReturn("Estrategia generada mock");
        when(auditRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(jobRepository.save(any())).thenAnswer(invocation -> {
            StrategyGenerationJob job = invocation.getArgument(0);
            if (job.getId() == null) {
                job.setId("job-123");
            }
            if (job.getCreatedAt() == null) {
                job.setCreatedAt(new Date());
            }
            if (job.getUpdatedAt() == null) {
                job.setUpdatedAt(new Date());
            }
            return job;
        });
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(authenticatedUserWithDefaultOrg());

        StrategyJobResponse response = service.createGenerationJob(validRequest(), () -> "user@test.com");

        assertNotNull(response);
        assertEquals("job-123", response.getJobId());
        assertEquals("QUEUED", response.getStatus());
        assertEquals(0, response.getProgressPct());
        assertEquals("QUEUED", response.getCurrentStage());
    }

    @Test
    void getGenerationJob_returnsJobForOwner() throws Exception {
        StrategyService service = new StrategyService();
        StrategyGenerationJobRepository jobRepository = mock(StrategyGenerationJobRepository.class);

        setField(service, "strategyGenerationJobRepository", jobRepository);

        StrategyGenerationJob job = new StrategyGenerationJob();
        job.setId("job-123");
        job.setCreatedBy("user@test.com");
        job.setStatus("RUNNING");
        job.setProgressPct(50);
        job.setCurrentStage("CALLING_AI");
        when(jobRepository.findById("job-123")).thenReturn(Optional.of(job));

        StrategyJobResponse response = service.getGenerationJob("job-123", () -> "user@test.com");

        assertNotNull(response);
        assertEquals("job-123", response.getJobId());
        assertEquals("RUNNING", response.getStatus());
        assertEquals(50, response.getProgressPct());
    }

    @Test
    void generateStrategy_usesAuthenticatedUserDefaultOrganization() throws Exception {
        StrategyService service = new StrategyService();

        MessageSource messageSource = mock(MessageSource.class);
        N8nClient n8nClient = mock(N8nClient.class);
        StrategyRepository strategyRepository = mock(StrategyRepository.class);
        StrategyAuditRepository auditRepository = mock(StrategyAuditRepository.class);
        ObjectMapper objectMapper = new ObjectMapper();
        SecurityUtils securityUtils = mock(SecurityUtils.class);

        setField(service, "messageSource", messageSource);
        setField(service, "n8nClient", n8nClient);
        setField(service, "strategyRepository", strategyRepository);
        setField(service, "auditRepository", auditRepository);
        setField(service, "objectMapper", objectMapper);
        setField(service, "securityUtils", securityUtils);

        when(messageSource.getMessage(anyString(), any(), any(Locale.class))).thenReturn("Estrategia generada mock");
        when(n8nClient.generateStrategy(any())).thenReturn("Estrategia generada mock");
        when(strategyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(auditRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(authenticatedUserWithDefaultOrg());

        Principal principal = () -> "user@test.com";
        StrategyResponse response = service.generateStrategy(validRequest(), principal);

        assertNotNull(response);
        assertEquals("Estrategia generada mock", response.getOutput());
        assertEquals("org-test-123", response.getOrgId());
        assertEquals("user@test.com", response.getCreatedBy());
    }

    @Test
    void generateStrategy_failsWhenAuthenticatedUserHasNoDefaultOrganization() throws Exception {
        StrategyService service = new StrategyService();

        MessageSource messageSource = mock(MessageSource.class);
        N8nClient n8nClient = mock(N8nClient.class);
        StrategyRepository strategyRepository = mock(StrategyRepository.class);
        StrategyAuditRepository auditRepository = mock(StrategyAuditRepository.class);
        ObjectMapper objectMapper = new ObjectMapper();
        SecurityUtils securityUtils = mock(SecurityUtils.class);

        setField(service, "messageSource", messageSource);
        setField(service, "n8nClient", n8nClient);
        setField(service, "strategyRepository", strategyRepository);
        setField(service, "auditRepository", auditRepository);
        setField(service, "objectMapper", objectMapper);
        setField(service, "securityUtils", securityUtils);

        User currentUser = User.builder()
            .email("user@test.com")
            .username("user")
            .organizations(new HashSet<>())
            .build();
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(currentUser);

        assertThrows(com.kraken.exceptions.IllegalOperationException.class,
            () -> service.generateStrategy(validRequest(), () -> "user@test.com"));
    }

    @Test
    void deleteVersion_promotesHighestRemainingVersionWhenDeletingActive() throws Exception {
        StrategyService service = new StrategyService();

        SecurityUtils securityUtils = mock(SecurityUtils.class);
        StrategyRepository strategyRepository = mock(StrategyRepository.class);
        StrategyVersionService strategyVersionService = mock(StrategyVersionService.class);
        StrategyAuditRepository auditRepository = mock(StrategyAuditRepository.class);

        setField(service, "securityUtils", securityUtils);
        setField(service, "strategyRepository", strategyRepository);
        setField(service, "strategyVersionService", strategyVersionService);
        setField(service, "auditRepository", auditRepository);
        setField(service, "objectMapper", new ObjectMapper());

        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(authenticatedUserWithDefaultOrg());
        when(auditRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Strategy current = new Strategy();
        current.setId(10L);
        current.setOrgId("org-test-123");
        current.setVersion(3);
        current.setStatus("GENERATED");
        current.setInputText("input v3");
        current.setOutput("out v3");

        when(strategyRepository.findByIdAndOrgId(10L, "org-test-123")).thenReturn(Optional.of(current));
        when(strategyVersionService.deleteVersion(10L, 3, "org-test-123")).thenReturn(true);

        StrategyVersionResponse remainingV2 = new StrategyVersionResponse();
        remainingV2.setStrategyId(10L);
        remainingV2.setVersion(2);
        remainingV2.setStatus("GENERATED");
        remainingV2.setInputText("input v2");
        remainingV2.setSystemType("web");
        remainingV2.setStack("react");
        remainingV2.setNfrs(new String[]{"performance"});
        remainingV2.setConstraints(new String[]{"no-external-apis"});
        remainingV2.setOutput("out v2");

        StrategyVersionResponse remainingV1 = new StrategyVersionResponse();
        remainingV1.setStrategyId(10L);
        remainingV1.setVersion(1);

        when(strategyVersionService.getVersions(10L, "org-test-123", true)).thenReturn(List.of(remainingV2, remainingV1));
        when(strategyRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        StrategyService.StrategyVersionDeleteResult result = service.deleteVersion(10L, 3, "user@test.com", () -> "user@test.com");

        assertEquals(true, result.deleted());
        assertEquals(false, result.strategyDeleted());
        assertEquals(2, current.getVersion());
        assertEquals("input v2", current.getInputText());
        assertEquals("out v2", current.getOutput());
        verify(strategyRepository).save(current);
        verify(strategyRepository, never()).delete(any());
    }

    @Test
    void deleteVersion_deletesWholeStrategyWhenLastVersionIsRemoved() throws Exception {
        StrategyService service = new StrategyService();

        SecurityUtils securityUtils = mock(SecurityUtils.class);
        StrategyRepository strategyRepository = mock(StrategyRepository.class);
        StrategyVersionService strategyVersionService = mock(StrategyVersionService.class);
        StrategyAuditRepository auditRepository = mock(StrategyAuditRepository.class);

        setField(service, "securityUtils", securityUtils);
        setField(service, "strategyRepository", strategyRepository);
        setField(service, "strategyVersionService", strategyVersionService);
        setField(service, "auditRepository", auditRepository);
        setField(service, "objectMapper", new ObjectMapper());

        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(authenticatedUserWithDefaultOrg());
        when(auditRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Strategy current = new Strategy();
        current.setId(20L);
        current.setOrgId("org-test-123");
        current.setVersion(1);
        current.setStatus("GENERATED");

        when(strategyRepository.findByIdAndOrgId(20L, "org-test-123")).thenReturn(Optional.of(current));
        when(strategyVersionService.deleteVersion(20L, 1, "org-test-123")).thenReturn(true);
        when(strategyVersionService.getVersions(20L, "org-test-123", true)).thenReturn(List.of());

        StrategyService.StrategyVersionDeleteResult result = service.deleteVersion(20L, 1, "user@test.com", () -> "user@test.com");

        assertEquals(true, result.deleted());
        assertEquals(true, result.strategyDeleted());
        verify(strategyRepository).delete(current);
        verify(strategyRepository, never()).save(any());
    }

    private static StrategyGenerationRequest validRequest() {
        StrategyGenerationRequest request = new StrategyGenerationRequest();
        request.setInputText("Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed do eiusmod tempor incididunt ut labore et dolore magna aliqua. Ut enim ad minim veniam, quis nostrud exercitation ullamco laboris.");
        request.setSystemType("web");
        request.setStack("react");
        request.setNfrs(new String[]{"performance"});
        request.setConstraints(new String[]{"no-external-apis"});
        return request;
    }

    private static User authenticatedUserWithDefaultOrg() {
        Organization organization = Organization.builder()
            .id("org-test-123")
            .name("Org Test")
            .slug("org-test")
            .build();
        UserOrganization userOrganization = UserOrganization.builder()
            .organization(organization)
            .isDefault(true)
            .build();
        Set<UserOrganization> organizations = new HashSet<>();
        organizations.add(userOrganization);
        return User.builder()
            .email("user@test.com")
            .username("user")
            .organizations(organizations)
            .build();
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = StrategyService.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
