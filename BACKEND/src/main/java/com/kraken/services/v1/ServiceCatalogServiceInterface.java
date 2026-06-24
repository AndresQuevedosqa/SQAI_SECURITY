package com.kraken.services.v1;

import com.kraken.dto.requests.v1.ServiceRequestDTO;
import com.kraken.dto.responses.v1.ServiceResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión del catálogo de servicios
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones de negocio relacionadas con los servicios registrados en el sistema.
 * Esta interfaz asegura consistencia en la definición de operaciones sobre el catálogo de servicios,
 */

public interface ServiceCatalogServiceInterface {
    List<ServiceResponseDTO> getAll(Long businessSectorId);
    ServiceResponseDTO getById(Long id);
    ServiceResponseDTO create(ServiceRequestDTO request);
    ServiceResponseDTO update(Long id, ServiceRequestDTO request);
    void delete(Long id);
}
