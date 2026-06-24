package com.kraken.repositories;

import com.kraken.models.AiIntegration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
/**
 * Este repositorio permite gestionar las integraciones de IA de manera estructurada, facilitando la búsqueda por proveedor y aprovechando las capacidades de Spring Data JPA
 * para consultas automáticas y personalizadas.
 */

@Repository
public interface AiIntegrationRepository extends JpaRepository<AiIntegration, Long> {
    List<AiIntegration> findByAiProvider_Id(Long aiProviderId);
}

