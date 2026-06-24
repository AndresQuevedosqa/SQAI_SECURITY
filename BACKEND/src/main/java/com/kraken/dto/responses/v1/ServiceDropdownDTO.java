package com.kraken.dto.responses.v1;

/**
 * DTO de respuesta simple para servicios en dropdown/select.
 * Se utiliza para filtros y listas desplegables donde solo se necesitan datos básicos del servicio.
 */
public record ServiceDropdownDTO(
        Long id,
        String name,
        String slug
) {}
