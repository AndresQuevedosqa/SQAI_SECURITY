/**
 * Este repositorio facilita la gestión de sectores de negocio, asegurando unicidad en sus identificadores y nombres, y aprovechando las capacidades
 * de Spring Data JPA para consultas automáticas y personalizadas.
 */

package com.kraken.repositories;

import com.kraken.models.BusinessSector;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BusinessSectorRepository extends JpaRepository<BusinessSector, Long> {
    boolean existsBySlug(String slug);
    boolean existsByName(String name);
    boolean existsBySlugAndIdNot(String slug, Long id);
    boolean existsByNameAndIdNot(String name, Long id);
    java.util.Optional<BusinessSector> findBySlug(String slug);

    @Query("""
            select distinct bs
            from BusinessSector bs
            join ServiceCatalog sc on sc.businessSector.id = bs.id
            where sc.id = :serviceId
            """)
    List<BusinessSector> findAllByServiceId(@Param("serviceId") Long serviceId);
}
