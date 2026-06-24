package com.kraken.services.v1;

import com.kraken.dto.requests.v1.CreateIntegrationConnectionRequestDTO;
import com.kraken.dto.requests.v1.UpdateIntegrationConnectionRequestDTO;
import com.kraken.dto.responses.v1.ConnectionActiveResponseDTO;
import com.kraken.dto.responses.v1.ConnectionDestinationResponseDTO;
import com.kraken.dto.responses.v1.ConnectionTestResult;
import com.kraken.dto.responses.v1.IntegrationConnectionResponseDTO;
import com.kraken.enums.ProviderEnum;
import com.kraken.exceptions.ConnectionAlreadyExistsException;
import com.kraken.exceptions.InvalidCredentialsException;
import com.kraken.exceptions.IllegalOperationException;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.IntegrationConnection;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.repositories.IntegrationConnectionRepository;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ConnectionService implements ConnectionServiceInterface {

    private final IntegrationConnectionRepository connectionRepository;
    private final ConnectionValidationService connectionValidationService;
    private final ProviderAdapterFactory providerAdapterFactory;
    private final CredentialService credentialService;
    private final SecurityUtils securityUtils;

    @Override
    @Transactional
    public IntegrationConnectionResponseDTO createConnection(CreateIntegrationConnectionRequestDTO request) {
        String organizationId = getCurrentOrganizationId();
        String userId = securityUtils.getCurrentAuthenticatedUser().getId();

        String provider = lower(request.getProvider());
        String environment = lower(request.getEnvironment());
        String normalizedBaseUrl = normalizeBaseUrl(request.getBaseUrl());

        if (connectionRepository
            .findActiveByOrgAndProviderAndEnvironmentForUpdate(organizationId, provider, environment)
            .isPresent()) {
            throw new ConnectionAlreadyExistsException("Ya existe una conexión activa para provider+environment");
        }

        ConnectionTestResult validation = connectionValidationService.test(provider, normalizedBaseUrl, request.getSecret(), request.getEmail());
        if (!validation.success()) {
            throw new InvalidCredentialsException(validation.message());
        }

        CredentialService.EncryptionResult encrypted = credentialService.encrypt(request.getSecret());

        IntegrationConnection entity = IntegrationConnection.builder()
            .organizationId(organizationId)
            .provider(provider)
            .baseUrl(normalizedBaseUrl)
            .project(request.getProject())
            .projectKey(request.getProjectKey())
            .environment(environment)
            .email(request.getEmail())
            .credentialType(lower(request.getCredentialType()))
            .encryptedSecret(encrypted.encryptedSecret())
            .iv(encrypted.iv())
            .status("enabled")
            .createdBy(userId)
            .build();

        try {
            return map(connectionRepository.save(entity));
        } catch (DataIntegrityViolationException ex) {
            throw new ConnectionAlreadyExistsException("Ya existe una conexión activa para provider+environment", ex);
        }
    }

    @Override
    @Transactional
    public IntegrationConnectionResponseDTO updateConnection(String id, UpdateIntegrationConnectionRequestDTO request) {
        String organizationId = getCurrentOrganizationId();

        IntegrationConnection current = connectionRepository.findByIdAndOrganizationId(id, organizationId)
            .orElseThrow(() -> new ResourceNotFoundException("Connection not found"));

        String provider = request.getProvider() != null ? lower(request.getProvider()) : current.getProvider();
        String environment = request.getEnvironment() != null ? lower(request.getEnvironment()) : current.getEnvironment();
        String baseUrl = request.getBaseUrl() != null ? normalizeBaseUrl(request.getBaseUrl()) : normalizeBaseUrl(current.getBaseUrl());
        String email = request.getEmail() != null ? request.getEmail() : current.getEmail();
        String secretPlain = request.getSecret() != null ? request.getSecret() : credentialService.decrypt(current.getEncryptedSecret(), current.getIv());

        ConnectionTestResult validation = connectionValidationService.test(provider, baseUrl, secretPlain, email);
        if (!validation.success()) {
            throw new InvalidCredentialsException(validation.message());
        }

        if ((request.getProvider() != null || request.getEnvironment() != null) && "enabled".equalsIgnoreCase(current.getStatus())) {
            connectionRepository.findActiveByOrgAndProviderAndEnvironmentForUpdate(organizationId, provider, environment)
                .filter(existing -> !existing.getId().equals(current.getId()))
                .ifPresent(existing -> {
                    throw new ConnectionAlreadyExistsException("Ya existe una conexión activa para provider+environment");
                });
        }

        current.setProvider(provider);
        current.setEnvironment(environment);
        current.setBaseUrl(baseUrl);
        if (request.getProject() != null) current.setProject(request.getProject());
        if (request.getProjectKey() != null) current.setProjectKey(request.getProjectKey());
        current.setEmail(email);
        if (request.getCredentialType() != null) current.setCredentialType(lower(request.getCredentialType()));
        if (request.getStatus() != null) current.setStatus(lower(request.getStatus()));

        if (request.getSecret() != null) {
            CredentialService.EncryptionResult encrypted = credentialService.encrypt(secretPlain);
            current.setEncryptedSecret(encrypted.encryptedSecret());
            current.setIv(encrypted.iv());
        }

        try {
            return map(connectionRepository.save(current));
        } catch (DataIntegrityViolationException ex) {
            throw new ConnectionAlreadyExistsException("Ya existe una conexión activa para provider+environment", ex);
        }
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {"connectionActive", "destinationValidation"}, allEntries = true)
    public IntegrationConnectionResponseDTO updateStatus(String id, String status) {
        String organizationId = getCurrentOrganizationId();
        String normalizedStatus = lower(status);
        if (!"enabled".equals(normalizedStatus) && !"disabled".equals(normalizedStatus)) {
            throw new IllegalOperationException("Status must be 'enabled' or 'disabled'");
        }

        IntegrationConnection current = connectionRepository.findByIdAndOrganizationId(id, organizationId)
            .orElseThrow(() -> new ResourceNotFoundException("Connection not found"));

        current.setStatus(normalizedStatus);
        return map(connectionRepository.save(current));
    }

    @Override
    @Transactional(readOnly = true)
    public ConnectionTestResult testConnection(String id) {
        String organizationId = getCurrentOrganizationId();

        IntegrationConnection connection = connectionRepository.findByIdAndOrganizationId(id, organizationId)
            .orElseThrow(() -> new ResourceNotFoundException("Connection not found"));

        String secretPlain = credentialService.decrypt(connection.getEncryptedSecret(), connection.getIv());
        return connectionValidationService.test(
            connection.getProvider(),
            connection.getBaseUrl(),
            secretPlain,
            connection.getEmail()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntegrationConnectionResponseDTO> listConnections(String provider, String environment, String status) {
        String organizationId = getCurrentOrganizationId();

        return connectionRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId).stream()
            .filter(c -> provider == null || c.getProvider().equalsIgnoreCase(provider))
            .filter(c -> environment == null || c.getEnvironment().equalsIgnoreCase(environment))
            .filter(c -> status == null || c.getStatus().equalsIgnoreCase(status))
            .map(this::map)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConnectionActiveResponseDTO> getActiveConnections() {
        String organizationId = getCurrentOrganizationId();

        return connectionRepository.findByOrganizationIdAndStatus(organizationId, "enabled").stream()
            .map(this::mapActive)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConnectionDestinationResponseDTO> getConnectionDestinations(String id, String stateFilter) {
        String organizationId = getCurrentOrganizationId();

        IntegrationConnection connection = connectionRepository.findByIdAndOrganizationId(id, organizationId)
            .orElseThrow(() -> new ResourceNotFoundException("Connection not found"));

        String secret = credentialService.decrypt(connection.getEncryptedSecret(), connection.getIv());
        Credentials credentials = new Credentials(secret, connection.getEmail());

        String projectKeyOrName = "jira".equalsIgnoreCase(connection.getProvider())
            ? (connection.getProjectKey() != null ? connection.getProjectKey() : connection.getProject())
            : connection.getProject();

        IProviderAdapter adapter = providerAdapterFactory.get(ProviderEnum.from(connection.getProvider()));
        List<String> states = normalizeStates(stateFilter);

        return adapter.listDestinations(connection.getBaseUrl(), projectKeyOrName, credentials, states).stream()
            .map(item -> new ConnectionDestinationResponseDTO(
                item.id(),
                item.name(),
                item.path(),
                item.type(),
                item.state(),
                item.displayName(),
                item.selectable()
            ))
            .toList();
    }

    private List<String> normalizeStates(String stateFilter) {
        if (stateFilter == null || stateFilter.isBlank()) {
            return List.of();
        }

        return java.util.Arrays.stream(stateFilter.split(","))
            .map(String::trim)
            .filter(s -> !s.isBlank())
            .map(String::toLowerCase)
            .distinct()
            .toList();
    }

    private String getCurrentOrganizationId() {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        Organization org = currentUser.getDefaultOrganization();
        if (org == null || org.getId() == null || org.getId().isBlank()) {
            throw new IllegalOperationException("El usuario autenticado no tiene organización por defecto");
        }
        return org.getId();
    }

    private String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null) {
            return null;
        }
        return baseUrl.replaceAll("/+$", "");
    }

    private String lower(String value) {
        return value == null ? null : value.trim().toLowerCase();
    }

    private IntegrationConnectionResponseDTO map(IntegrationConnection c) {
        return new IntegrationConnectionResponseDTO(
            c.getId(),
            c.getProvider(),
            c.getProject(),
            c.getProjectKey(),
            c.getEnvironment(),
            c.getStatus(),
            c.getBaseUrl(),
            c.getEmail(),
            c.getCreatedAt(),
            c.getUpdatedAt()
        );
    }

    private ConnectionActiveResponseDTO mapActive(IntegrationConnection c) {
        return new ConnectionActiveResponseDTO(
            c.getId(),
            c.getProvider(),
            c.getProject(),
            c.getProjectKey(),
            c.getEnvironment(),
            c.getStatus(),
            c.getBaseUrl()
        );
    }
}
