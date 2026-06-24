package com.kraken.services.v1;

import com.kraken.dto.requests.v1.AiProviderRequestDTO;
import com.kraken.dto.responses.v1.AiProviderResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.AiProvider;
import com.kraken.repositories.AiProviderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
/**
 * Servicio para la gestión de proveedores de Inteligencia Artificial.
 * Este servicio actúa como puente entre la capa de repositorios y los controladores, encapsulando la lógica de negocio y asegurando que las operaciones sobre proveedores
 * de AI se realicen de manera consistente y segura.
 */

@Service
@RequiredArgsConstructor
public class AiProviderService implements AiProviderServiceInterface {

    private final AiProviderRepository repository;

    @Override
    @Transactional(readOnly = true)
    public List<AiProviderResponseDTO> getAll() {
        return repository.findAll().stream()
                .map(this::map)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AiProviderResponseDTO getById(Long id) {
        AiProvider entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AI Provider not found"));
        return map(entity);
    }

    @Override
    @Transactional
    public AiProviderResponseDTO create(AiProviderRequestDTO request) {
        AiProvider entity = AiProvider.builder()
                .name(request.name())
                .description(request.description())
                .parameters(request.parameters())
                .build();
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public AiProviderResponseDTO update(Long id, AiProviderRequestDTO request) {
        AiProvider entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AI Provider not found"));
        if (request.name() != null) entity.setName(request.name());
        if (request.description() != null) entity.setDescription(request.description());
        if (request.parameters() != null) entity.setParameters(request.parameters());
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("AI Provider not found");
        }
        repository.deleteById(id);
    }

    private AiProviderResponseDTO map(AiProvider e) {
        return new AiProviderResponseDTO(
                e.getId(),
                e.getName(),
                e.getDescription(),
                e.getParameters(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}

