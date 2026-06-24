package com.kraken.services.v1;

import com.kraken.dto.requests.v1.ExternalTokenRequestDTO;
import com.kraken.dto.responses.v1.ExternalTokenResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.ExternalToken;
import com.kraken.repositories.ExternalTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
/**
 * Servicio para la gestión de tokens externos ({@link ExternalToken}).
 * Implementa la interfaz y proporciona operacione de negocio sobre los tokens externos, incluyendo creación, actualización, consulta y eliminación.

 * Este servicio actúa como puente entre la capa de repositorios y los controladores, encapsulando la lógica de negocio y asegurando que las operaciones sobre tokens externos
 * se realicen de manera consistente y segura.
 */

@Service
@RequiredArgsConstructor
public class ExternalTokenService implements ExternalTokenServiceInterface {

    private final ExternalTokenRepository repository;

    @Override
    @Transactional(readOnly = true)
    public List<ExternalTokenResponseDTO> getAll() {
        return repository.findAll().stream()
                .map(this::map)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ExternalTokenResponseDTO getById(Long id) {
        ExternalToken entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("External Token not found"));
        return map(entity);
    }

    @Override
    @Transactional
    public ExternalTokenResponseDTO create(ExternalTokenRequestDTO request) {
        ExternalToken entity = ExternalToken.builder()
                .externalService(request.externalService())
                .url(request.url())
                .username(request.username())
                .password(request.password())
                .accessToken(request.accessToken())
                .refreshToken(request.refreshToken())
                .expiresAt(request.expiresAt())
                .metadata(request.metadata())
                .build();
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public ExternalTokenResponseDTO update(Long id, ExternalTokenRequestDTO request) {
        ExternalToken entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("External Token not found"));
        if (request.externalService() != null) entity.setExternalService(request.externalService());
        if (request.url() != null) entity.setUrl(request.url());
        if (request.username() != null) entity.setUsername(request.username());
        if (request.password() != null) entity.setPassword(request.password());
        if (request.accessToken() != null) entity.setAccessToken(request.accessToken());
        if (request.refreshToken() != null) entity.setRefreshToken(request.refreshToken());
        if (request.expiresAt() != null) entity.setExpiresAt(request.expiresAt());
        if (request.metadata() != null) entity.setMetadata(request.metadata());
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("External Token not found");
        }
        repository.deleteById(id);
    }

    private ExternalTokenResponseDTO map(ExternalToken e) {
        return new ExternalTokenResponseDTO(
                e.getId(),
                e.getExternalService(),
                e.getUrl(),
                e.getUsername(),
                e.getPassword() != null && !e.getPassword().isBlank(),
                e.getAccessToken() != null && !e.getAccessToken().isBlank(),
                e.getRefreshToken() != null && !e.getRefreshToken().isBlank(),
                e.getExpiresAt(),
                e.getMetadata(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}

