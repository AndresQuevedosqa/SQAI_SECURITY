package com.kraken.services.v1;

import com.kraken.enums.ProviderEnum;
import com.kraken.exceptions.UnsupportedProviderException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProviderAdapterFactory {

    private final JiraAdapter jiraAdapter;
    private final AzureDevOpsAdapter azureDevOpsAdapter;

    public IProviderAdapter get(ProviderEnum provider) {
        if (provider == null) {
            throw new UnsupportedProviderException("Unsupported provider: null");
        }

        return switch (provider) {
            case JIRA -> jiraAdapter;
            case AZURE_DEVOPS -> azureDevOpsAdapter;
        };
    }
}