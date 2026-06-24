package com.kraken.services.v1;

import com.kraken.dto.requests.v1.AiIntegrationRequestDTO;
import com.kraken.dto.responses.v1.AiIntegrationResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.AiIntegration;
import com.kraken.models.AiProvider;
import com.kraken.repositories.AiIntegrationRepository;
import com.kraken.repositories.AiProviderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
/**
 * Servicio para la gestión de integraciones de Inteligencia Artificial.
 * Este servicio actúa como puente entre la capa de repositorios y los controladores, encapsulando la lógica de negocio y asegurando que las operaciones sobre integraciones
 * de AI se realicen de manera consistente y segura.
 */

@Service
@RequiredArgsConstructor
public class AiIntegrationService implements AiIntegrationServiceInterface {

    private final AiIntegrationRepository integrationRepository;
    private final AiProviderRepository providerRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AiIntegrationResponseDTO> getAll() {
        return integrationRepository.findAll().stream()
                .map(this::map)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AiIntegrationResponseDTO getById(Long id) {
        AiIntegration entity = integrationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AI Integration not found"));
        return map(entity);
    }

    @Override
    @Transactional
    public AiIntegrationResponseDTO create(AiIntegrationRequestDTO request) {
        AiProvider provider = providerRepository.findById(request.aiProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("AI Provider not found"));
        AiIntegration.AiIntegrationBuilder builder = AiIntegration.builder()
                .aiProvider(provider)
                .apiKey(request.apiKey())
                .model(request.model());
        if (request.timeout() != null) {
            builder.timeout(request.timeout());
        }
        AiIntegration entity = builder.build();
        return map(integrationRepository.save(entity));
    }

    @Override
    @Transactional
    public AiIntegrationResponseDTO update(Long id, AiIntegrationRequestDTO request) {
        AiIntegration entity = integrationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AI Integration not found"));

        if (request.aiProviderId() != null) {
            AiProvider provider = providerRepository.findById(request.aiProviderId())
                    .orElseThrow(() -> new ResourceNotFoundException("AI Provider not found"));
            entity.setAiProvider(provider);
        }
        if (request.apiKey() != null && !request.apiKey().isBlank()) {
            entity.setApiKey(request.apiKey());
        }
        entity.setModel(request.model());
        if (request.timeout() != null) {
            entity.setTimeout(request.timeout());
        }

        return map(integrationRepository.save(entity));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!integrationRepository.existsById(id)) {
            throw new ResourceNotFoundException("AI Integration not found");
        }
        integrationRepository.deleteById(id);
    }

    private AiIntegrationResponseDTO map(AiIntegration e) {
        return new AiIntegrationResponseDTO(
                e.getId(),
                e.getAiProvider() != null ? e.getAiProvider().getId() : null,
                e.getAiProvider() != null ? e.getAiProvider().getName() : null,
                e.getModel(),
                e.getTimeout(),
                e.getApiKey() != null && !e.getApiKey().isBlank(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}
