package com.kraken.services.v1;

import com.kraken.dto.requests.v1.KnowledgeBaseRecordUpdateRequestDTO;
import com.kraken.dto.responses.v1.KnowledgeBaseFiltersResponseDTO;
import com.kraken.dto.responses.v1.KnowledgeBaseRecordResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface KnowledgeBaseServiceInterface {
    Page<KnowledgeBaseRecordResponseDTO> getAll(String sector, String servicio, String flujo, String query, Pageable pageable);

    KnowledgeBaseRecordResponseDTO getById(Long id);

    KnowledgeBaseRecordResponseDTO update(Long id, KnowledgeBaseRecordUpdateRequestDTO request);

    KnowledgeBaseFiltersResponseDTO getFilters();

    // Punto 1: filtrar por test_estandard (flujoNegocio)
    Page<KnowledgeBaseRecordResponseDTO> getByTestEstandard(String testEstandard, Pageable pageable);

    // Punto 2: servicios asociados a un sector (bidireccional)
    List<String> getServiciosBySector(String sector);

    // Punto 2: sectores asociados a un servicio (bidireccional)
    List<String> getSectoresByServicio(String servicio);

    // Nuevos endpoints: registros completos filtrados por sector/servicio
    Page<KnowledgeBaseRecordResponseDTO> getRecordsBySector(String sector, Pageable pageable);

    Page<KnowledgeBaseRecordResponseDTO> getRecordsByServicio(String servicio, Pageable pageable);

    // Nuevos métodos: traer todos los sectores
    List<String> getAllSectores();

    // Método flexible: filtrar por sector y/o servicios (array)
    // Si sector es null retorna todos los registros
    // Si servicios es null/vacío retorna todos los registros del sector
    // Si ambos se proporciona filtra por sector AND servicios
    Page<KnowledgeBaseRecordResponseDTO> getBySectorAndServicios(String sector, List<String> servicios, Pageable pageable);

    // Método específico para cargar servicios en un dropdown/select
    // Recibe un sector y retorna lista de servicios asociados ordenados alfabéticamente
    List<String> getServiciosDropdownBySector(String sector);
}
