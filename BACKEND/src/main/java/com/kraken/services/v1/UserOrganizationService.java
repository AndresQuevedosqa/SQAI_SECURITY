package com.kraken.services.v1;

import com.kraken.dto.requests.v1.UserOrganizationRequestDTO;
import com.kraken.dto.requests.v1.UserOrganizationSyncRequestDTO;
import com.kraken.dto.responses.v1.UserOrganizationResponseDTO;
import com.kraken.exceptions.ConflictException;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.repositories.OrganizationRepository;
import com.kraken.repositories.UserOrganizationRepository;
import com.kraken.repositories.UserRepository;
import com.kraken.utilities.SecurityUtils;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
/**
 * Servicio para la gestión de organizaciones asociadas a usuarios
 * Implementa la interfaz y proporciona operaciones de negocio para consultar, asignar, sincronizar y eliminar organizaciones vinculadas a usuarios,
 * incluyendo la gestión de la organización predeterminada.

 * Este servicio asegura que las relaciones entre usuarios y organizaciones se gestionen de manera consistente,
 * manteniendo la integridad de las asociaciones y garantizando que siempre exista una única organización predeterminada por usuario.
 */

@Service
@RequiredArgsConstructor
public class UserOrganizationService implements UserOrganizationServiceInterface {
    private final SecurityUtils securityUtils;
    private final UserOrganizationRepository userOrganizationRepository;
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;

    @Override
    @Transactional(readOnly = true)
    public List<UserOrganizationResponseDTO> getOrganizationsByDefaultuser() {
        User user = securityUtils.getCurrentAuthenticatedUser();
        return userOrganizationRepository.findByUserAndDeletedAtIsNull(user).stream()
                .map(this::mapToDTO)
                .toList();
    }
   
    @Override
    @Transactional(readOnly = true)
    public List<UserOrganizationResponseDTO> getUserOrganizations(String userId) {
        User user = getUser(userId);
        return userOrganizationRepository.findByUserAndDeletedAtIsNull(user).stream()
                .map(this::mapToDTO)
                .toList();
    }

    @Override
    @Transactional
    public UserOrganizationResponseDTO addOrganizationToUser(String userId, UserOrganizationRequestDTO request) {
        User user = getUser(userId);
        Organization organization = getOrganization(request.getOrganizationId());

        if (userOrganizationRepository.existsByUserAndOrganizationAndDeletedAtIsNull(user, organization)) {
            throw new ConflictException("User already belongs to this organization");
        }

        UserOrganization userOrganization = new UserOrganization();
        userOrganization.setUser(user);
        userOrganization.setOrganization(organization);

        if (Boolean.TRUE.equals(request.getIsDefault())) {
            userOrganizationRepository.clearDefaultOrganization(user);
            userOrganization.setIsDefault(true);
        }

        UserOrganization saved = userOrganizationRepository.save(userOrganization);
        return mapToDTO(saved);
    }

    @Override
    @Transactional
    public void syncUserOrganizations(UserOrganizationSyncRequestDTO syncDTO) {
        User user = getUser(syncDTO.getUserId());
        
        // 1. Eliminar todas las asignaciones previas (soft delete)
        userOrganizationRepository.deleteByUser(user);
        
        // 2. Crear nuevas asignaciones
        for (String orgId : syncDTO.getOrganizationIds()) {
            Organization org = getOrganization(orgId);
            
            UserOrganization userOrg = new UserOrganization();
            userOrg.setUser(user);
            userOrg.setOrganization(org);
            userOrg.setIsDefault(orgId.equals(syncDTO.getDefaultOrganizationId()));
            
            userOrganizationRepository.save(userOrg);
        }
        
        // 3. Asegurar que solo una sea default (por si no vino en la lista)
        if (syncDTO.getDefaultOrganizationId() != null) {
            userOrganizationRepository.ensureSingleDefaultOrganization(
                user.getId(), 
                syncDTO.getDefaultOrganizationId()
            );
        }
    }

    @Override
    @Transactional
    public UserOrganizationResponseDTO setDefaultOrganization(String userId, String organizationId) {
        User user = getUser(userId);
        Organization organization = getOrganization(organizationId);

        UserOrganization userOrg = userOrganizationRepository
                .findByUserAndOrganizationAndDeletedAtIsNull(user, organization)
                .orElseThrow(() -> new ResourceNotFoundException("User is not associated with this organization"));

        userOrganizationRepository.clearDefaultOrganization(user);
        userOrg.setIsDefault(true);
        
        UserOrganization updated = userOrganizationRepository.save(userOrg);
        return mapToDTO(updated);
    }
    
    @Override
    @Transactional
    public UserOrganizationResponseDTO setDefaultOrganizationToUser(String organizationId) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        Organization organization = getOrganization(organizationId);

        UserOrganization userOrg = userOrganizationRepository
                .findByUserAndOrganizationAndDeletedAtIsNull(user, organization)
                .orElseThrow(() -> new ResourceNotFoundException("User is not associated with this organization"));

        userOrganizationRepository.clearDefaultOrganization(user);
        userOrg.setIsDefault(true);
        
        UserOrganization updated = userOrganizationRepository.save(userOrg);
        return mapToDTO(updated);
    }

    @Override
    @Transactional
    public void removeOrganizationFromUser(String userId, String organizationId) {
        User user = getUser(userId);
        Organization organization = getOrganization(organizationId);

        UserOrganization userOrg = userOrganizationRepository
                .findByUserAndOrganizationAndDeletedAtIsNull(user, organization)
                .orElseThrow(() -> new ResourceNotFoundException("User is not associated with this organization"));

        if (userOrg.getIsDefault()) {
            // Opcional: Asignar otra organización como predeterminada
            assignNewDefaultOrganization(user);
        }

        userOrg.setDeletedAt(LocalDateTime.now());
        userOrganizationRepository.save(userOrg);
    }

    @Override
    @Transactional(readOnly = true)
    public UserOrganizationResponseDTO getDefaultOrganization(String userId) {
        User user = getUser(userId);
        return userOrganizationRepository.findByUserAndIsDefaultTrueAndDeletedAtIsNull(user)
                .map(this::mapToDTO)
                .orElseThrow(() -> new ResourceNotFoundException("User has no default organization"));
    }

    private User getUser(String userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
    }

    private Organization getOrganization(String organizationId) {
        return organizationRepository.findByIdAndDeletedAtIsNull(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with id: " + organizationId));
    }

    private void assignNewDefaultOrganization(User user) {
        List<UserOrganization> otherOrgs = userOrganizationRepository.findByUserAndDeletedAtIsNull(user);
        if (!otherOrgs.isEmpty()) {
            UserOrganization newDefault = otherOrgs.get(0);
            newDefault.setIsDefault(true);
            userOrganizationRepository.save(newDefault);
        }
    }

    private UserOrganizationResponseDTO mapToDTO(UserOrganization userOrg) {
        return UserOrganizationResponseDTO.builder()
                .id(userOrg.getId())
                .userId(userOrg.getUser().getId())
                .organizationId(userOrg.getOrganization().getId())
                .organizationName(userOrg.getOrganization().getName())
                .organizationSlug(userOrg.getOrganization().getSlug())
                .isDefault(userOrg.getIsDefault())
                .createdAt(userOrg.getCreatedAt())
                .build();
    }
}