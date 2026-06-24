package com.kraken.services.v1;

import com.kraken.dto.requests.v1.BusinessSectorRequestDTO;
import com.kraken.dto.responses.v1.BusinessSectorResponseDTO;
import com.kraken.dto.responses.v1.BusinessSectorServiceOptionDTO;
import com.kraken.dto.responses.v1.ServiceDropdownDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.BusinessSector;
import com.kraken.models.ServiceCatalog;
import com.kraken.repositories.BusinessSectorRepository;
import com.kraken.repositories.ServiceCatalogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
/**
 * Servicio para la gestión de sectores de negocio ({@link BusinessSector}).
 * Implementa la interfaz y proporciona operaciones de negocio sobre los sectores de negocio, incluyendo creación, actualización, consulta y eliminación.

 * Este servicio actúa como puente entre la capa de repositorios y los controladores, encapsulando la lógica de negocio y asegurando que las operaciones sobre sectores de negocio
 * se realicen de manera consistente y segura.
 */

@Service
@RequiredArgsConstructor
public class BusinessSectorService implements BusinessSectorServiceInterface {

    private final BusinessSectorRepository repository;
    private final ServiceCatalogRepository serviceCatalogRepository;

    @Override
    @Transactional(readOnly = true)
    public List<BusinessSectorResponseDTO> getAll(Long serviceId) {
        List<BusinessSector> sectors = serviceId == null
                ? repository.findAll()
                : repository.findAllByServiceId(serviceId);

        Map<Long, List<BusinessSectorServiceOptionDTO>> servicesBySector = buildServicesBySectorMap(sectors);

        return sectors.stream()
                .map(sector -> map(sector, servicesBySector.getOrDefault(sector.getId(), List.of())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BusinessSectorResponseDTO getById(Long id) {
        BusinessSector entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Business Sector not found"));

        List<BusinessSectorServiceOptionDTO> services = serviceCatalogRepository.findAllByBusinessSectorId(id).stream()
                .map(this::mapServiceOption)
                .toList();

        return map(entity, services);
    }

    @Override
    @Transactional
    public BusinessSectorResponseDTO create(BusinessSectorRequestDTO request) {
        if (repository.existsBySlug(request.slug())) {
            throw new com.kraken.exceptions.DuplicateResourceException("Business Sector slug already exists");
        }
        if (repository.existsByName(request.name())) {
            throw new com.kraken.exceptions.DuplicateResourceException("Business Sector name already exists");
        }
        BusinessSector entity = BusinessSector.builder()
                .slug(request.slug())
                .name(request.name())
                .isActive(request.isActive() != null ? request.isActive() : true)
                .build();

        BusinessSector saved = repository.save(entity);
        return map(saved, List.of());
    }

    @Override
    @Transactional
    public BusinessSectorResponseDTO update(Long id, BusinessSectorRequestDTO request) {
        BusinessSector entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Business Sector not found"));
        if (request.slug() != null) {
            if (repository.existsBySlugAndIdNot(request.slug(), id)) {
                throw new com.kraken.exceptions.DuplicateResourceException("Business Sector slug already exists");
            }
            entity.setSlug(request.slug());
        }
        if (request.name() != null) {
            if (repository.existsByNameAndIdNot(request.name(), id)) {
                throw new com.kraken.exceptions.DuplicateResourceException("Business Sector name already exists");
            }
            entity.setName(request.name());
        }
        if (request.isActive() != null) entity.setActive(request.isActive());

        BusinessSector saved = repository.save(entity);
        List<BusinessSectorServiceOptionDTO> services = serviceCatalogRepository.findAllByBusinessSectorId(saved.getId()).stream()
                .map(this::mapServiceOption)
                .toList();

        return map(saved, services);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Business Sector not found");
        }
        repository.deleteById(id);
    }

    private Map<Long, List<BusinessSectorServiceOptionDTO>> buildServicesBySectorMap(List<BusinessSector> sectors) {
        if (sectors == null || sectors.isEmpty()) {
            return Collections.emptyMap();
        }

        List<Long> sectorIds = sectors.stream()
                .map(BusinessSector::getId)
                .filter(Objects::nonNull)
                .toList();

        if (sectorIds.isEmpty()) {
            return Collections.emptyMap();
        }

        return serviceCatalogRepository.findAllByBusinessSectorIdIn(sectorIds).stream()
                .collect(Collectors.groupingBy(
                        service -> service.getBusinessSector().getId(),
                        Collectors.mapping(this::mapServiceOption, Collectors.toList())
                ));
    }

    private BusinessSectorServiceOptionDTO mapServiceOption(ServiceCatalog service) {
        return new BusinessSectorServiceOptionDTO(
                service.getId(),
                service.getSlug(),
                service.getName(),
                service.isActive()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceDropdownDTO> getServicesByBusinessSectorId(Long businessSectorId) {
        if (businessSectorId == null || businessSectorId <= 0) {
            throw new IllegalArgumentException("Business Sector ID must be a positive number");
        }
        return serviceCatalogRepository.findAllByBusinessSectorId(businessSectorId).stream()
                .map(service -> new com.kraken.dto.responses.v1.ServiceDropdownDTO(
                        service.getId(),
                        service.getName(),
                        service.getSlug()
                ))
                .toList();
    }

    private BusinessSectorResponseDTO map(BusinessSector sector, List<BusinessSectorServiceOptionDTO> services) {
        return new BusinessSectorResponseDTO(
                sector.getId(),
                sector.getSlug(),
                sector.getName(),
                sector.isActive(),
                sector.getCreatedAt(),
                sector.getUpdatedAt(),
                services
        );
    }
}
