package com.kraken.services.v1;

import com.kraken.dto.requests.v1.PromptRequestDTO;
import com.kraken.dto.responses.v1.PromptResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.Prompt;
import com.kraken.models.User;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.repositories.PromptRepository;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Servicio para la gestión de prompts
 * Implementa la interfaz y proporciona operaciones de negocio sobre los prompts
 * creados por los usuarios, incluyendo creación, actualización,
 * consulta, aprobación, desaprobación y eliminación.
 * 
 * Este servicio actúa como puente entre la capa de repositorios y los
 * controladores, la lógica de negocio y asegurando que las operaciones sobre
 * prompts
 * se realicen de manera consistente y segura.
 */

@Service
@RequiredArgsConstructor
public class PromptService implements PromptServiceInterface {

    private final PromptRepository repository;
    private final SecurityUtils securityUtils;
    private final LibraryApplicationRepository libraryApplicationRepository;

    @Override
    @Transactional(readOnly = true)
    public List<PromptResponseDTO> getAll(String name, String createdBy, LocalDate createdDate) {
        final LocalDateTime from = createdDate != null ? createdDate.atStartOfDay() : null;
        final LocalDateTime to = createdDate != null ? createdDate.plusDays(1).atStartOfDay() : null;

        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();
        String organizationId = libraryApplicationRepository.findOrganizationIdByLibraryApplicationId(applicationId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found for the given application"));
        List<String> libraryApplicationIds = libraryApplicationRepository
            .findLibraryApplicationIdsByOrganizationId(organizationId);

        // Filtrar solo prompts que pertenecen a la organización del usuario actual
        if (libraryApplicationIds.isEmpty()) {
            return List.of();
        }

        List<Prompt> prompts = repository.findByLibraryApplicationIdIn(libraryApplicationIds);
        
        if (name != null && !name.trim().isEmpty()) {
            String nameLower = name.trim().toLowerCase();
            prompts = prompts.stream()
                .filter(p -> (p.getName() != null && p.getName().toLowerCase().contains(nameLower))
                    || (p.getDescription() != null && p.getDescription().toLowerCase().contains(nameLower)))
                .toList();
        }

        if (createdBy != null && !createdBy.trim().isEmpty()) {
            prompts = prompts.stream()
                .filter(p -> p.getCreatedBy() != null && createdBy.equalsIgnoreCase(p.getCreatedBy().getUsername()))
                .toList();
        }

        if (from != null && to != null) {
            prompts = prompts.stream()
                .filter(p -> p.getCreatedAt() != null && !p.getCreatedAt().isBefore(from)
                    && p.getCreatedAt().isBefore(to))
                .toList();
        }

        return prompts.stream().map(this::map).toList();
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    @Override
    @Transactional(readOnly = true)
    public PromptResponseDTO getById(Long id) {
        Prompt entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prompt not found"));
        return map(entity);
    }

    @Transactional(readOnly = true)
    public String getDescriptionById(Long id) {
        Prompt entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prompt not found"));
        return entity.getDescription();
    }

    @Override
    @Transactional
    public PromptResponseDTO create(PromptRequestDTO request) {
        User current = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = current.getProfile().getApplication().getId();
        // Obtener la organización del usuario actual
        String organizationId = libraryApplicationRepository.findOrganizationIdByLibraryApplicationId(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found for the given application"));
        List<String> libraryApplicationIds = libraryApplicationRepository
                .findLibraryApplicationIdsByOrganizationId(organizationId);

        // Validar nombre duplicado solo dentro de la misma organización
        if (repository.findByNameAndLibraryApplicationIds(request.getName(), libraryApplicationIds).isPresent()) {
            throw new IllegalArgumentException("Ya existe un prompt con ese nombre en la organización actual.");
        }

        Prompt entity = Prompt.builder()
                .name(request.getName())
                .description(request.getDescription())
                .shared(Boolean.TRUE.equals(request.getShared()))
                .createdBy(current)
                .libraryApplicationId(applicationId)
                .master(request.getMaster() != null ? request.getMaster() : 0)
                .build();
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public PromptResponseDTO update(Long id, PromptRequestDTO request) {
        Prompt entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prompt not found"));

        // Validar nombre duplicado solo si el nombre cambia
        if (request.getName() != null && !request.getName().equalsIgnoreCase(entity.getName())) {
            // Obtener la organización del usuario actual
            User current = securityUtils.getCurrentAuthenticatedUser();
            String applicationId = current.getProfile().getApplication().getId();
            String organizationId = libraryApplicationRepository.findOrganizationIdByLibraryApplicationId(applicationId)
                    .orElseThrow(
                            () -> new ResourceNotFoundException("Organization not found for the given application"));
            List<String> libraryApplicationIds = libraryApplicationRepository
                    .findLibraryApplicationIdsByOrganizationId(organizationId);
            repository.findByNameAndLibraryApplicationIds(request.getName(), libraryApplicationIds)
                    .filter(p -> !p.getId().equals(id))
                    .ifPresent(p -> {
                        throw new IllegalArgumentException(
                                "Ya existe un prompt con ese nombre en la organización actual.");
                    });
            entity.setName(request.getName());
        }
        if (request.getDescription() != null)
            entity.setDescription(request.getDescription());
        if (request.getShared() != null)
            entity.setShared(request.getShared());
        if (request.getMaster() != null)
            entity.setMaster(request.getMaster());
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Prompt not found");
        }
        repository.deleteById(id);
    }

    @Override
    @Transactional
    public PromptResponseDTO approve(Long id) {
        Prompt entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prompt not found"));
        entity.setApproved(true);
        //entity.setShared(true);
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public PromptResponseDTO disapprove(Long id) {
        Prompt entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prompt not found"));
        entity.setApproved(false);
        entity.setShared(false);
        return map(repository.save(entity));
    }

    private PromptResponseDTO map(Prompt e) {
        return new PromptResponseDTO(
                e.getId(),
                e.getName(),
                e.getDescription(),
                e.isShared(),
                e.isApproved(),
                e.getCreatedBy() != null ? e.getCreatedBy().getId() : null,
                e.getCreatedAt(),
                e.getUpdatedAt(),
                e.getMaster());
    }
}
