package com.kraken.services.v1;

import com.kraken.dto.requests.v1.OrganizationRequestDTO;
import com.kraken.dto.responses.v1.OrganizationResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de organizaciones
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones de negocio relacionadas con las organizaciones.
 */

public interface OrganizationServiceInterface {
    List<OrganizationResponseDTO> getAllOrganizations();
    OrganizationResponseDTO getOrganizationById(String id);
    OrganizationResponseDTO getOrganizationBySlug(String slug);
    OrganizationResponseDTO createOrganization(OrganizationRequestDTO organizationDTO);
    OrganizationResponseDTO updateOrganization(String id, OrganizationRequestDTO organizationDTO);
    void deleteOrganization(String id);
    OrganizationResponseDTO updateGeneralInfo(String id, OrganizationRequestDTO dto);
    OrganizationResponseDTO updateStatus(String id, boolean active);
    List<String> getDisabledResources(String id);
    List<String> getOrganizationLogs (String id);
}