package com.kraken.services.v1;

import com.kraken.dto.requests.v1.UserProfileRequestDTO;
import com.kraken.dto.responses.v1.UserProfileResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.LibraryApplication;
import com.kraken.models.Organization;
import com.kraken.models.Role;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.models.UserProfile;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.repositories.UserOrganizationRepository;
import com.kraken.repositories.UserProfileRepository;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserProfileService {
    private final UserProfileRepository userProfileRepository;
    private final LibraryApplicationRepository libraryApplicationRepository;
    private final UserOrganizationRepository userOrganizationRepository;
    private final SecurityUtils securityUtils;

    @Transactional
    public UserProfileResponseDTO updateOrCreateProfile(UserProfileRequestDTO request) {
        // Obtener usuario autenticado.
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        
        // Buscar perfil existente
        UserProfile profile = userProfileRepository.findByUser(currentUser)
                .orElse(new UserProfile());
        
        profile.setUser(currentUser);
        profile.setFirstName(request.getFirstName());
        profile.setLastName(request.getLastName());
        profile.setProfilePictureUrl(request.getProfilePictureUrl());
        
        UserProfile savedProfile = userProfileRepository.save(profile);

        Organization defaultOrganization = userOrganizationRepository
                .findByUserAndIsDefaultTrueAndDeletedAtIsNull(currentUser)
                .map(UserOrganization::getOrganization)
                .orElse(null);

        return mapToDTO(currentUser, savedProfile, defaultOrganization);
    }

    @Transactional
    public UserProfileResponseDTO setDefaultApplicationToUser(String libraryApplicationId) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        LibraryApplication application = libraryApplicationRepository.findById(libraryApplicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Aplicación no encontrada"));

        UserProfile profile = userProfileRepository.findByUser(currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Perfil no encontrado"));

        profile.setApplication(application);

        UserProfile savedProfile = userProfileRepository.save(profile);

        Organization defaultOrganization = userOrganizationRepository
                .findByUserAndIsDefaultTrueAndDeletedAtIsNull(currentUser)
                .map(UserOrganization::getOrganization)
                .orElse(null);

        return mapToDTO(currentUser, savedProfile, defaultOrganization);
    }

    @Transactional(readOnly = true)
    public UserProfileResponseDTO getCurrentUserProfile() {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();

        UserProfile profile = userProfileRepository.findByUser(currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Perfil no encontrado para el usuario actual"));

        Organization defaultOrganization = userOrganizationRepository
                .findByUserAndIsDefaultTrueAndDeletedAtIsNull(currentUser)
                .map(UserOrganization::getOrganization)
                .orElse(null);

        return mapToDTO(currentUser, profile, defaultOrganization);
    }
    
    private UserProfileResponseDTO mapToDTO(User currentUser, UserProfile profile, Organization defaultOrganization) {
        Role role = currentUser.getRoles().stream().findFirst().orElse(null);
        return UserProfileResponseDTO.builder()
                .firstName(profile.getFirstName())
                .lastName(profile.getLastName())
                .profilePictureUrl(profile.getProfilePictureUrl())
                .updatedAt(profile.getUpdatedAt())
                .username(currentUser.getUsername())
                .email(currentUser.getEmail())
                .roleId(role != null ? role.getId() : null)
                .roleName(role != null ? role.getName() : null)
                .organization(
                        defaultOrganization != null ?
                                UserProfileResponseDTO.Organization.builder()
                                        .organizationName(defaultOrganization.getName())
                                        .organizationID(defaultOrganization.getId())
                                        .organizationActive(defaultOrganization.getActive() != null && defaultOrganization.getActive() != 0)
                                        .build()
                                : null
                )
                .application(
                        profile.getApplication() != null ?
                                UserProfileResponseDTO.Application.builder()
                                        .applicationName(profile.getApplication().getName())
                                        .applicationID(profile.getApplication().getId())
                                        .build()
                                : null
                )
                .build();
    }
}
