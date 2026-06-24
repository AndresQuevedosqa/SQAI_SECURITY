package com.kraken.repositories;

import com.kraken.models.LibraryApplication;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Este repositorio facilita la gestión de aplicaciones de librería, asegurando
 * unicidad en sus nombres dentro de cada organización y permitiendo consultas
 * específicas para validar existencia, obtener identificadores y relacionar
 * aplicaciones con organizaciones.
 */

@Repository
public interface LibraryApplicationRepository extends JpaRepository<LibraryApplication, String> {
        List<LibraryApplication> findByOrganizationIdAndDeletedAtIsNull(String organizationId);

        // Devuelve todas las aplicaciones asociadas a una organización (incluyendo eliminadas o inactivas)
        List<LibraryApplication> findByOrganizationId(String organizationId);

    @Query("SELECT la, o.name FROM LibraryApplication la JOIN Organization o ON la.organizationId = o.id WHERE la.organizationId = :organizationId AND la.active = true AND la.deletedAt IS NULL")
    List<LibraryApplication> findByOrganizationIdAndActiveTrueAndDeletedAtIsNull(
            @Param("organizationId") String organizationId);

    boolean existsByNameAndOrganizationIdAndDeletedAtIsNull(String name, String organizationId);

    @Query("SELECT la.id FROM LibraryApplication la WHERE la.organizationId = :organizationId")
    List<String> findLibraryApplicationIdsByOrganizationId(String organizationId);

    @Query("SELECT la.organizationId FROM LibraryApplication la WHERE la.id = :libraryApplicationId")
    Optional<String> findOrganizationIdByLibraryApplicationId(
            @Param("libraryApplicationId") String libraryApplicationId);

    @Query("SELECT la, o.name FROM LibraryApplication la JOIN Organization o ON la.organizationId = o.id")
    List<Object[]> findAllWithOrganizationName();

    List<LibraryApplication> findByIdIn(List<String> libraryApplicationIds);
}