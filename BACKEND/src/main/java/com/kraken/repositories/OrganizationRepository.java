package com.kraken.repositories;

import com.kraken.models.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
/**
 * Este repositorio facilita la gestión de organizaciones de manera estructurada,permitiendo consultas específicas por identificador, slug o nombre, y asegurando
 * la unicidad de las organizaciones activas dentro del sistema.
 */

@Repository
public interface OrganizationRepository extends JpaRepository<Organization, String> {

    List<Organization> findByDeletedAtIsNull();
    
    Optional<Organization> findByIdAndDeletedAtIsNull(String id);
    
    Optional<Organization> findBySlugAndDeletedAtIsNull(String slug);
    
    boolean existsByNameAndDeletedAtIsNull(String name);
    
    boolean existsBySlugAndDeletedAtIsNull(String slug);
}