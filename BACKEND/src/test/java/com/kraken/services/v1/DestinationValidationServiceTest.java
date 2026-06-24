package com.kraken.services.v1;

import com.kraken.enums.ProviderEnum;
import com.kraken.exceptions.DestinationNotFoundException;
import com.kraken.exceptions.ProviderUnavailableException;
import com.kraken.models.IntegrationConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.SocketTimeoutException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(SpringExtension.class)
@ActiveProfiles("destination-validation-unit-test")
@ContextConfiguration(classes = DestinationValidationServiceTest.TestConfig.class)
class DestinationValidationServiceTest {

    @Autowired
    private DestinationValidationService destinationValidationService;

    @Autowired
    private ProviderAdapterFactory providerAdapterFactory;

    @Autowired
    private IProviderAdapter providerAdapter;

    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void setUp() {
        Mockito.reset(providerAdapterFactory, providerAdapter);
        if (cacheManager.getCache("destinationValidation") != null) {
            cacheManager.getCache("destinationValidation").clear();
        }
    }

    @Test
    void validateDestination_doesNotThrow_whenSprintExists() {
        IntegrationConnection connection = IntegrationConnection.builder()
            .id("conn-jira")
            .provider("jira")
            .baseUrl("https://jira.company.com")
            .project("Project")
            .projectKey("PRJ")
            .build();

        Credentials credentials = new Credentials("secret", "qa@company.com");
        when(providerAdapterFactory.get(ProviderEnum.JIRA)).thenReturn(providerAdapter);
        when(providerAdapter.destinationExists("https://jira.company.com", "PRJ", "Sprint 1", credentials)).thenReturn(true);

        assertDoesNotThrow(() -> destinationValidationService.validateDestination(connection, "Sprint 1", credentials));
        verify(providerAdapter).destinationExists("https://jira.company.com", "PRJ", "Sprint 1", credentials);
    }

    @Test
    void validateDestination_throwsDestinationNotFound_whenSprintMissing() {
        IntegrationConnection connection = IntegrationConnection.builder()
            .id("conn-jira-2")
            .provider("jira")
            .baseUrl("https://jira.company.com")
            .project("Project")
            .projectKey("PRJ")
            .build();

        Credentials credentials = new Credentials("secret", "qa@company.com");
        when(providerAdapterFactory.get(ProviderEnum.JIRA)).thenReturn(providerAdapter);
        when(providerAdapter.destinationExists("https://jira.company.com", "PRJ", "Sprint X", credentials)).thenReturn(false);

        assertThrows(
            DestinationNotFoundException.class,
            () -> destinationValidationService.validateDestination(connection, "Sprint X", credentials)
        );
    }

    @Test
    void validateDestination_throwsProviderUnavailable_onTimeout() {
        IntegrationConnection connection = IntegrationConnection.builder()
            .id("conn-ado")
            .provider("azure_devops")
            .baseUrl("https://dev.azure.com/company")
            .project("MyProject")
            .build();

        Credentials credentials = new Credentials("pat", null);
        when(providerAdapterFactory.get(ProviderEnum.AZURE_DEVOPS)).thenReturn(providerAdapter);
        when(providerAdapter.destinationExists("https://dev.azure.com/company", "MyProject", "Folder/Sprint", credentials))
            .thenThrow(new RuntimeException(new SocketTimeoutException("timeout")));

        assertThrows(
            ProviderUnavailableException.class,
            () -> destinationValidationService.validateDestination(connection, "Folder/Sprint", credentials)
        );
    }

    @Test
    void validateDestination_usesCache_onSecondCall() {
        IntegrationConnection connection = IntegrationConnection.builder()
            .id("conn-cache")
            .provider("jira")
            .baseUrl("https://jira.company.com")
            .project("Project")
            .projectKey("PRJ")
            .build();

        Credentials credentials = new Credentials("secret", "qa@company.com");
        when(providerAdapterFactory.get(ProviderEnum.JIRA)).thenReturn(providerAdapter);
        when(providerAdapter.destinationExists("https://jira.company.com", "PRJ", "Sprint Cache", credentials)).thenReturn(true);

        destinationValidationService.validateDestination(connection, "Sprint Cache", credentials);
        destinationValidationService.validateDestination(connection, "Sprint Cache", credentials);

        verify(providerAdapterFactory, times(1)).get(ProviderEnum.JIRA);
        verify(providerAdapter, times(1)).destinationExists("https://jira.company.com", "PRJ", "Sprint Cache", credentials);
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableCaching
    @Profile("destination-validation-unit-test")
    static class TestConfig {

        @Bean
        DestinationValidationService destinationValidationService(ProviderAdapterFactory providerAdapterFactory) {
            return new DestinationValidationService(providerAdapterFactory);
        }

        @Bean
        ProviderAdapterFactory providerAdapterFactory() {
            return Mockito.mock(ProviderAdapterFactory.class);
        }

        @Bean
        IProviderAdapter providerAdapter() {
            return Mockito.mock(IProviderAdapter.class);
        }

        @Bean
        CacheManager cacheManager() {
            // Dynamic mode so any cache name is created on demand; avoids
            // "Cannot find cache named 'X'" when integration test context
            // component-scans this nested config.
            return new ConcurrentMapCacheManager();
        }
    }
}