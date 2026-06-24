package com.kraken.dto.responses.v1;

/**
 * Opcion de servicio asociada a un sector de negocio para filtros cruzados.
 */
public record BusinessSectorServiceOptionDTO(
        Long id,
        String slug,
        String name,
        boolean isActive
) {}
