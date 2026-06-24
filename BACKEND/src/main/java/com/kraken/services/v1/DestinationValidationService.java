package com.kraken.services.v1;

import com.kraken.enums.ProviderEnum;
import com.kraken.exceptions.DestinationNotFoundException;
import com.kraken.exceptions.ProviderUnavailableException;
import com.kraken.models.IntegrationConnection;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DestinationValidationService {

    private final ProviderAdapterFactory providerAdapterFactory;

    @Cacheable(value = "destinationValidation", key = "#connection.id + '_' + #sprintOrFolder")
    public void validateDestination(IntegrationConnection connection,
                                    String sprintOrFolder,
                                    Credentials credentials) {
        if (sprintOrFolder == null || sprintOrFolder.isBlank()) {
            return;
        }

        boolean exists;
        try {
            ProviderEnum provider = ProviderEnum.from(connection.getProvider());
            IProviderAdapter adapter = providerAdapterFactory.get(provider);
            String projectKeyOrName = "jira".equalsIgnoreCase(connection.getProvider())
                ? (connection.getProjectKey() != null ? connection.getProjectKey() : connection.getProject())
                : connection.getProject();

            exists = adapter.destinationExists(
                connection.getBaseUrl(),
                projectKeyOrName,
                sprintOrFolder,
                credentials
            );
        } catch (ProviderUnavailableException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            if (isTimeoutException(ex)) {
                throw new ProviderUnavailableException(
                    "Provider unavailable while validating destination for " + connection.getProvider()
                );
            }
            throw ex;
        }

        if (!exists) {
            throw new DestinationNotFoundException(
                "Destination not found for provider " + connection.getProvider() + ": " + sprintOrFolder
            );
        }
    }

    private boolean isTimeoutException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof java.net.SocketTimeoutException
                || current instanceof java.net.http.HttpTimeoutException
                || current instanceof java.util.concurrent.TimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
