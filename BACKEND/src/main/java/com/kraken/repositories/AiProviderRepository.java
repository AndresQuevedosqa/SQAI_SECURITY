package com.kraken.repositories;

import com.kraken.models.AiProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
/**
 * Este repositorio facilita la gestión de proveedores de IA, asegurando unicidad en sus nombres y aprovechando las capacidades de Spring Data JPA
 * para consultas automáticas y personalizadas.
 * </p>
 */

@Repository
public interface AiProviderRepository extends JpaRepository<AiProvider, Long> {
    Optional<AiProvider> findByName(String name);
}

