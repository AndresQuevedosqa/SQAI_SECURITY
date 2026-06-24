package com.kraken.services.v1;

import com.kraken.enums.ProviderEnum;
import com.kraken.exceptions.UnsupportedProviderException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class ProviderAdapterFactoryTest {

    @Test
    void get_jira_returnsJiraAdapter() {
        JiraAdapter jiraAdapter = mock(JiraAdapter.class);
        AzureDevOpsAdapter azureDevOpsAdapter = mock(AzureDevOpsAdapter.class);
        ProviderAdapterFactory factory = new ProviderAdapterFactory(jiraAdapter, azureDevOpsAdapter);

        IProviderAdapter result = factory.get(ProviderEnum.JIRA);

        assertSame(jiraAdapter, result);
    }

    @Test
    void get_azureDevOps_returnsAzureAdapter() {
        JiraAdapter jiraAdapter = mock(JiraAdapter.class);
        AzureDevOpsAdapter azureDevOpsAdapter = mock(AzureDevOpsAdapter.class);
        ProviderAdapterFactory factory = new ProviderAdapterFactory(jiraAdapter, azureDevOpsAdapter);

        IProviderAdapter result = factory.get(ProviderEnum.AZURE_DEVOPS);

        assertSame(azureDevOpsAdapter, result);
    }

    @Test
    void get_null_throwsUnsupportedProviderException() {
        JiraAdapter jiraAdapter = mock(JiraAdapter.class);
        AzureDevOpsAdapter azureDevOpsAdapter = mock(AzureDevOpsAdapter.class);
        ProviderAdapterFactory factory = new ProviderAdapterFactory(jiraAdapter, azureDevOpsAdapter);

        assertThrows(UnsupportedProviderException.class, () -> factory.get(null));
    }
}
