package com.kraken.services.v1;

import com.kraken.dto.requests.v1.OrganizationRequestDTO;
import com.kraken.dto.responses.v1.OrganizationResponseDTO;
import com.kraken.exceptions.ConflictException;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.repositories.OrganizationRepository;
import com.kraken.utilities.LoggerUtil;
import com.kraken.utilities.SecurityUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
/**
 * Servicio para la gestión de organizaciones
 * Implementa la interfaz y proporciona operaciones de negocio sobre las organizaciones, incluyendo creación, actualización, consulta y eliminación lógica.

 * Este servicio actúa como puente entre la capa de repositorios y los controladores, encapsulando la lógica de negocio y asegurando que las operaciones sobre organizaciones
 * se realicen de manera consistente y segura.
 */

@Service
@RequiredArgsConstructor
public class OrganizationService implements OrganizationServiceInterface {

    private final OrganizationRepository organizationRepository;
    private final SecurityUtils securityUtils;
    private final OrganizationAuditLogService auditLogService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional(readOnly = true)
    public List<OrganizationResponseDTO> getAllOrganizations() {
        return organizationRepository.findByDeletedAtIsNull().stream()
                .map(this::mapToDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public OrganizationResponseDTO getOrganizationById(String id) {
        Organization organization = organizationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with id: " + id));
        return mapToDTO(organization);
    }

    @Override
    @Transactional(readOnly = true)
    public OrganizationResponseDTO getOrganizationBySlug(String slug) {
        Organization organization = organizationRepository.findBySlugAndDeletedAtIsNull(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with slug: " + slug));
        return mapToDTO(organization);
    }

    @Override
    @Transactional
    public OrganizationResponseDTO createOrganization(OrganizationRequestDTO organizationDTO) {
        // Validaciones de campos requeridos
        if (organizationDTO.getName() == null || organizationDTO.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("El campo 'name' es obligatorio y no puede estar vacío");
        }
        
        if (organizationDTO.getSlug() == null || organizationDTO.getSlug().trim().isEmpty()) {
            throw new IllegalArgumentException("El campo 'slug' es obligatorio y no puede estar vacío");
        }

        if (organizationRepository.existsByNameAndDeletedAtIsNull(organizationDTO.getName())) {
            throw new ConflictException("Organization name already exists");
        }
        
        if (organizationRepository.existsBySlugAndDeletedAtIsNull(organizationDTO.getSlug())) {
            throw new ConflictException("Organization slug already exists");
        }

        Organization organization = new Organization();
        organization.setName(organizationDTO.getName());
        organization.setSlug(organizationDTO.getSlug());
        organization.setDescription(organizationDTO.getDescription());
        organization.setActive(organizationDTO.isActive() ? 1 : 0);

        Organization saved = organizationRepository.save(organization);
        
        // Registrar auditoría de creación
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        try {
            Map<String, Object> details = buildOrganizationSnapshot(saved);
            details.put("target_organization_id", saved.getId());
            String sessionOrganizationId = resolveAuditOrganizationId(currentUser, saved.getId());
            auditLogService.logAction(sessionOrganizationId, "CREATE", currentUser.getId(), objectMapper.writeValueAsString(details));
        } catch (Exception e) {
              LoggerUtil.info("Failed to log organization audit for create action: " + e.getMessage());
        }
        
        return mapToDTO(saved);
    }

    @Override
    @Transactional
    public OrganizationResponseDTO updateOrganization(String id, OrganizationRequestDTO organizationDTO) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        Organization existing = organizationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with id: " + id));
        String previousName = existing.getName();
        String previousSlug = existing.getSlug();
        String previousDescription = existing.getDescription();
        Integer previousActive = existing.getActive();

        //Validación de rol
        boolean isAdmin = currentUser.hasRole("ADMIN");
        boolean isLeader = currentUser.hasRole("LEADER");

        if (!existing.getName().equals(organizationDTO.getName()) && 
            organizationRepository.existsByNameAndDeletedAtIsNull(organizationDTO.getName())) {
            throw new ConflictException("Organization name already exists");
        }

        if (organizationDTO.getSlug() != null && 
            !organizationDTO.getSlug().equals(existing.getSlug()) && 
            organizationRepository.existsBySlugAndDeletedAtIsNull(organizationDTO.getSlug())) {
            throw new ConflictException("Organization slug already exists");
        }

        //Para que el analista no pueda eliminar
        if(isLeader && !isAdmin && !organizationDTO.isActive()) {
            throw new ConflictException("No tiene permisos para desactivar la organización");
        }

        existing.setName(organizationDTO.getName());
        existing.setDescription(organizationDTO.getDescription());
        existing.setActive(organizationDTO.isActive() ? 1 : 0);
        if (organizationDTO.getSlug() != null) {
            existing.setSlug(organizationDTO.getSlug());
        }
        existing.setUpdatedAt(LocalDateTime.now());
        Organization updated = organizationRepository.save(existing);

        //Log de modificación para trazabilidad básica
        LoggerUtil.info("Organization modificada: " + updated.getId() + " modificada por el usuario: " + currentUser.getUsername());
        
        // Registrar auditoría de actualización
        try {
            Map<String, Object> details = new HashMap<>();
            Map<String, Object> previous = new HashMap<>();
            previous.put("name", previousName);
            previous.put("slug", previousSlug);
            previous.put("description", previousDescription);
            previous.put("active", previousActive);
            details.put("previous", previous);
            details.put("current", buildOrganizationSnapshot(updated));
            details.put("modified_name_previous", previousName);
            details.put("modified_name_current", updated.getName());
            details.put("target_organization_id", updated.getId());
            String sessionOrganizationId = resolveAuditOrganizationId(currentUser, updated.getId());
            auditLogService.logAction(sessionOrganizationId, "UPDATE", currentUser.getId(), objectMapper.writeValueAsString(details));
        } catch (Exception e) {
              LoggerUtil.info("Failed to log organization audit for update action: " + e.getMessage());
        }
        
        return mapToDTO(updated);
    }

    @Override
    @Transactional
    public void deleteOrganization(String id) {
        Organization organization = organizationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with id: " + id));
        String previousName = organization.getName();
        String previousSlug = organization.getSlug();
        organization.setDeletedAt(LocalDateTime.now());
        organizationRepository.save(organization);
        
        // Registrar auditoría de eliminación
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        try {
            Map<String, Object> details = new HashMap<>();
            details.put("name", previousName);
            details.put("slug", previousSlug);
            details.put("deletedAt", organization.getDeletedAt());
            details.put("target_organization_id", organization.getId());
            String sessionOrganizationId = resolveAuditOrganizationId(currentUser, organization.getId());
            auditLogService.logAction(sessionOrganizationId, "DELETE", currentUser.getId(), objectMapper.writeValueAsString(details));
        } catch (Exception e) {
              LoggerUtil.info("Failed to log organization audit for delete action: " + e.getMessage());
        }
    }

    @Override
    @Transactional
    public OrganizationResponseDTO updateGeneralInfo(String id, OrganizationRequestDTO dto) {
        Organization organization = organizationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with id: " + id));
        String previousName = organization.getName();
        String previousSlug = organization.getSlug();
        String previousDescription = organization.getDescription();

        // Validar name si viene en el request
        if (dto.getName() != null && !dto.getName().equals(organization.getName()) && 
            organizationRepository.existsByNameAndDeletedAtIsNull(dto.getName())) {
            throw new ConflictException("Organization name already exists");
        }

        // Validar slug si viene en el request
        if (dto.getSlug() != null && !dto.getSlug().equals(organization.getSlug()) && 
            organizationRepository.existsBySlugAndDeletedAtIsNull(dto.getSlug())) {
            throw new ConflictException("Organization slug already exists");
        }

        // Actualizar name si viene
        if (dto.getName() != null) {
            organization.setName(dto.getName());
        }

        // Actualizar slug si viene
        if (dto.getSlug() != null) {
            organization.setSlug(dto.getSlug());
        }

        // Actualizar description si viene
        if (dto.getDescription() != null) {
            organization.setDescription(dto.getDescription());
        }

        organization.setUpdatedAt(LocalDateTime.now());
        Organization updated = organizationRepository.save(organization);
        LoggerUtil.info("Organization general info updated: " + organization.getId());
        
        // Registrar auditoría de actualización de información general
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        try {
            Map<String, Object> details = new HashMap<>();
            Map<String, Object> previous = new HashMap<>();
            previous.put("name", previousName);
            previous.put("slug", previousSlug);
            previous.put("description", previousDescription);
            details.put("previous", previous);
            details.put("current", buildOrganizationSnapshot(updated));
            details.put("modified_name_previous", previousName);
            details.put("modified_name_current", updated.getName());
            details.put("target_organization_id", updated.getId());
            String sessionOrganizationId = resolveAuditOrganizationId(currentUser, updated.getId());
            auditLogService.logAction(sessionOrganizationId, "UPDATE", currentUser.getId(), objectMapper.writeValueAsString(details));
        } catch (Exception e) {
              LoggerUtil.info("Failed to log organization audit for updateGeneralInfo action: " + e.getMessage());
        }
        
        return mapToDTO(updated);
    }

    @Override
    @Transactional
    public OrganizationResponseDTO updateStatus(String id, boolean active) {
        Organization organization = organizationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with id: " + id));
        Integer previousActive = organization.getActive();
        String previousName = organization.getName();

        // Convertir boolean a 0 o 1: true = 1 (activo), false = 0 (inactivo)
        organization.setActive(active ? 1 : 0);
        organization.setUpdatedAt(LocalDateTime.now());
        Organization updated = organizationRepository.save(organization);
        
        String status = active ? "activated" : "deactivated";
        LoggerUtil.info("Organization status updated: " + organization.getId() + " - " + status);
        
        // Registrar auditoría de cambio de estado
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        try {
            Map<String, Object> details = new HashMap<>();
            details.put("active_previous", previousActive);
            details.put("active_current", updated.getActive());
            details.put("status", status);
            details.put("modified_name_previous", previousName);
            details.put("modified_name_current", updated.getName());
            details.put("target_organization_id", updated.getId());
            String sessionOrganizationId = resolveAuditOrganizationId(currentUser, updated.getId());
            auditLogService.logAction(sessionOrganizationId, "UPDATE", currentUser.getId(), objectMapper.writeValueAsString(details));
        } catch (Exception e) {
              LoggerUtil.info("Failed to log organization audit for updateStatus action: " + e.getMessage());
        }
        
        return mapToDTO(updated);
    }

    @Override
    public List<String> getDisabledResources(String id) {
        return List.of();
    }

    @Override
    public List<String> getOrganizationLogs(String id) {
        return List.of();
    }


    private OrganizationResponseDTO mapToDTO(Organization organization) {
        return OrganizationResponseDTO.builder()
                .id(organization.getId())
                .name(organization.getName())
                .slug(organization.getSlug())
                .createdAt(organization.getCreatedAt())
                .description(organization.getDescription())
                .updatedAt(organization.getUpdatedAt())
                .active(organization.getActive())
                .build();
    }

    private String resolveAuditOrganizationId(User currentUser, String fallbackOrganizationId) {
        if (currentUser != null
                && currentUser.getDefaultOrganization() != null
                && currentUser.getDefaultOrganization().getId() != null
                && !currentUser.getDefaultOrganization().getId().isBlank()) {
            return currentUser.getDefaultOrganization().getId();
        }
        return fallbackOrganizationId;
    }

    private Map<String, Object> buildOrganizationSnapshot(Organization organization) {
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("name", organization.getName());
        snapshot.put("slug", organization.getSlug());
        snapshot.put("description", organization.getDescription());
        snapshot.put("active", organization.getActive());
        return snapshot;
    }
}