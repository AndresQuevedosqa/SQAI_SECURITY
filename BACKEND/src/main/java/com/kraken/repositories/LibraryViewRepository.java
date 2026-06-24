package com.kraken.repositories;

import com.kraken.models.LibraryView;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
// Ajustamos el tipo genérico de Vista -> View
/**
 * Este repositorio facilita la gestión de vistas de librería, permitiendo consultas específicas por nombre, aplicación o combinación de ambas, y aprovechando las capacidades
 * de Spring Data JPA para generar automáticamente las consultas basadas en convenciones de nombres.
 */

@Repository
public interface LibraryViewRepository extends JpaRepository<LibraryView, String> {
    Optional<LibraryView> findByName(String name);
    List<LibraryView> findByLibraryApplicationId(String libraryApplicationId);
    Optional<LibraryView> findByNameAndLibraryApplicationId(String name, String libraryApplicationId);
}
