
package com.kraken.repositories;

import com.kraken.models.TestStandardTransversal;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

import com.kraken.models.TestStandardTransversal;
import org.springframework.data.jpa.repository.JpaRepository;
/**
 * Este repositorio facilita la gestión de estándares transversales de prueba, asegurando unicidad en sus identificadores y nombres, y aprovechando las capacidades
 * de Spring Data JPA para consultas automáticas y personalizadas.
 */

public interface TestStandardTransversalRepository extends JpaRepository<TestStandardTransversal, Long> {
    boolean existsBySlug(String slug);
    boolean existsByName(String name);
    boolean existsBySlugAndIdNot(String slug, Long id);
    boolean existsByNameAndIdNot(String name, Long id);
    Optional<TestStandardTransversal> findBySlug(String slug);
}
