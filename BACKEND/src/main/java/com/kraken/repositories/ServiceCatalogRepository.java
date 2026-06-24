package com.kraken.repositories;

import com.kraken.models.ServiceCatalog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
/**
 * Este repositorio facilita la gestión del catálogo de servicios de manera estructurada, asegurando unicidad en sus identificadores y nombres, y permitiendo consultas específicas
 * por sector de negocio. Aprovecha las capacidades de Spring Data JPA para consultas automáticas y personalizadas.
 */

public interface ServiceCatalogRepository extends JpaRepository<ServiceCatalog, Long> {
    boolean existsBySlug(String slug);
    boolean existsByName(String name);
    boolean existsBySlugAndIdNot(String slug, Long id);
    boolean existsByNameAndIdNot(String name, Long id);
    List<ServiceCatalog> findAllByBusinessSectorId(Long businessSectorId);
    List<ServiceCatalog> findAllByBusinessSectorIdIn(List<Long> businessSectorIds);
}
