package com.kraken.services.v1;

import com.kraken.dto.requests.v1.ServiceRequestDTO;
import com.kraken.dto.responses.v1.ServiceResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.BusinessSector;
import com.kraken.models.ServiceCatalog;
import com.kraken.repositories.BusinessSectorRepository;
import com.kraken.repositories.ServiceCatalogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
/**
 * Servicio para la gestión del catálogo de servicios
 * Implementa la interfaz y proporciona operaciones negocio sobre los servicios registrados en el sistema, incluyendo creación, actualización, consulta y eliminación.
 */

@Service
@RequiredArgsConstructor
public class ServiceCatalogService implements ServiceCatalogServiceInterface {

    private final ServiceCatalogRepository repository;
    private final BusinessSectorRepository businessSectorRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ServiceResponseDTO> getAll(Long businessSectorId) {
        List<ServiceCatalog> services = businessSectorId == null
                ? repository.findAll()
                : repository.findAllByBusinessSectorId(businessSectorId);
        return services.stream()
                .map(this::map)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceResponseDTO getById(Long id) {
        ServiceCatalog entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found"));
        return map(entity);
    }

    @Override
    @Transactional
    public ServiceResponseDTO create(ServiceRequestDTO request) {
        if (repository.existsBySlug(request.slug())) {
            throw new com.kraken.exceptions.DuplicateResourceException("Service slug already exists");
        }
        if (repository.existsByName(request.name())) {
            throw new com.kraken.exceptions.DuplicateResourceException("Service name already exists");
        }
        BusinessSector businessSector = businessSectorRepository.findById(request.businessSectorId())
                .orElseThrow(() -> new ResourceNotFoundException("Business sector not found"));
        ServiceCatalog entity = ServiceCatalog.builder()
                .slug(request.slug())
                .name(request.name())
                .businessSector(businessSector)
                .isActive(request.isActive() == null ? true : request.isActive())
                .build();
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public ServiceResponseDTO update(Long id, ServiceRequestDTO request) {
        ServiceCatalog entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found"));
        if (request.slug() != null) {
            if (repository.existsBySlugAndIdNot(request.slug(), id)) {
                throw new com.kraken.exceptions.DuplicateResourceException("Service slug already exists");
            }
            entity.setSlug(request.slug());
        }
        if (request.name() != null) {
            if (repository.existsByNameAndIdNot(request.name(), id)) {
                throw new com.kraken.exceptions.DuplicateResourceException("Service name already exists");
            }
            entity.setName(request.name());
        }
        if (request.businessSectorId() != null) {
            BusinessSector businessSector = businessSectorRepository.findById(request.businessSectorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Business sector not found"));
            entity.setBusinessSector(businessSector);
        }
        if (request.isActive() != null) entity.setActive(request.isActive());
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Service not found");
        }
        repository.deleteById(id);
    }

    private ServiceResponseDTO map(ServiceCatalog e) {
        return new ServiceResponseDTO(
                e.getId(),
                e.getSlug(),
                e.getName(),
                e.getBusinessSector() != null ? e.getBusinessSector().getId() : null,
                e.isActive(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}
