package com.kraken.services.v1;

import com.kraken.dto.requests.v1.UserOrganizationRequestDTO;
import com.kraken.dto.requests.v1.UserOrganizationSyncRequestDTO;
import com.kraken.dto.responses.v1.UserOrganizationResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de organizaciones asociadas a usuarios
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones de negocio relacionadas con las asociaciones entre usuarios y organizaciones,
 * incluyendo la gestión de la organización predeterminada.
 */

public interface UserOrganizationServiceInterface {
    List<UserOrganizationResponseDTO> getOrganizationsByDefaultuser();
    List<UserOrganizationResponseDTO> getUserOrganizations(String userId);
    UserOrganizationResponseDTO addOrganizationToUser(String userId, UserOrganizationRequestDTO request);
    UserOrganizationResponseDTO setDefaultOrganization(String userId, String organizationId);
    UserOrganizationResponseDTO setDefaultOrganizationToUser(String organizationId);
    void removeOrganizationFromUser(String userId, String organizationId);
    void syncUserOrganizations(UserOrganizationSyncRequestDTO request);
    UserOrganizationResponseDTO getDefaultOrganization(String userId);
}