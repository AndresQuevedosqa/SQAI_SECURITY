package com.kraken.services.v1;

import com.kraken.dto.requests.v1.BusinessSectorRequestDTO;
import com.kraken.dto.responses.v1.BusinessSectorResponseDTO;
import com.kraken.dto.responses.v1.ServiceDropdownDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de sectores de negocio ({@link com.kraken.models.BusinessSector}).
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones de negocio relacionadas con los sectores de negocio.
 * Esta interfaz asegura consistencia en la definición de operaciones sobre sectores de negocio, separando el contrato de la implementación y facilitando la extensibilidad y el mantenimiento
 * del sistema.
 */

public interface BusinessSectorServiceInterface {
    List<BusinessSectorResponseDTO> getAll(Long serviceId);
    BusinessSectorResponseDTO getById(Long id);
    BusinessSectorResponseDTO create(BusinessSectorRequestDTO request);
    BusinessSectorResponseDTO update(Long id, BusinessSectorRequestDTO request);
    void delete(Long id);
    List<ServiceDropdownDTO> getServicesByBusinessSectorId(Long businessSectorId);
}
