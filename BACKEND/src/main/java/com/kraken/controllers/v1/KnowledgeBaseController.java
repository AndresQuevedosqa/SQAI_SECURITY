package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.KnowledgeBaseRecordUpdateRequestDTO;
import com.kraken.dto.responses.v1.KnowledgeBaseFiltersResponseDTO;
import com.kraken.dto.responses.v1.KnowledgeBaseRecordResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.KnowledgeBaseServiceInterface;
import com.kraken.dto.responses.v1.KnowledgeBaseRecordDiagnosticDTO;
import com.kraken.repositories.KnowledgeBaseRecordRepository;
import com.kraken.models.KnowledgeBaseRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/knowledge-base")
@RequiredArgsConstructor
public class KnowledgeBaseController {

    private final KnowledgeBaseServiceInterface service;
    private final KnowledgeBaseRecordRepository repository;

    @GetMapping
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<Page<KnowledgeBaseRecordResponseDTO>> getAll(
            @RequestParam(value = "sector", required = false) String sector,
            @RequestParam(value = "servicio", required = false) String servicio,
            @RequestParam(value = "flujo", required = false) String flujo,
            @RequestParam(value = "q", required = false) String query,
            Pageable pageable
    ) {
        return ResponseEntity.ok(service.getAll(sector, servicio, flujo, query, pageable));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.KNOWLEDGE_BASE_VIEW)
    public ResponseEntity<KnowledgeBaseRecordResponseDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.KNOWLEDGE_RULES_EDIT)
    public ResponseEntity<?> update(@PathVariable Long id,
                                    @Valid @RequestBody(required = false) KnowledgeBaseRecordUpdateRequestDTO request) {
        try {
            return ResponseEntity.ok(service.update(id, request));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", ex.getMessage()));
        }
    }

    @GetMapping("/filters")
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<KnowledgeBaseFiltersResponseDTO> getFilters() {
        return ResponseEntity.ok(service.getFilters());
    }

    /**
     * Punto 1: Endpoint dedicado para filtrar registros por test_estandard (flujo de negocio).
     * GET /api/v1/knowledge-base/test-estandard?value=NOMBRE_ESTANDAR
     */
    @GetMapping("/test-estandard")
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<Page<KnowledgeBaseRecordResponseDTO>> getByTestEstandard(
            @RequestParam("value") String testEstandard,
            Pageable pageable
    ) {
        return ResponseEntity.ok(service.getByTestEstandard(testEstandard, pageable));
    }

    /**
     * Punto 2: Filtro bidireccional — dado un sector, retorna los servicios asociados a ese sector.
     * GET /api/v1/knowledge-base/filters/servicios-by-sector?sector=NOMBRE_SECTOR
     */
    @GetMapping("/filters/servicios-by-sector")
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<List<String>> getServiciosBySector(
            @RequestParam("sector") String sector
    ) {
        return ResponseEntity.ok(service.getServiciosBySector(sector));
    }

    /**
     * Punto 2: Filtro bidireccional — dado un servicio, retorna los sectores que tienen ese servicio.
     * GET /api/v1/knowledge-base/filters/sectores-by-servicio?servicio=NOMBRE_SERVICIO
     */
    @GetMapping("/filters/sectores-by-servicio")
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<List<String>> getSectoresByServicio(
            @RequestParam("servicio") String servicio
    ) {
        return ResponseEntity.ok(service.getSectoresByServicio(servicio));
    }

    /**
     * Nuevo: dado un sector, retorna los registros completos asociados a ese sector.
     * GET /api/v1/knowledge-base/filters/by-sector?sector=NOMBRE_SECTOR&page=0&size=20
     */
    @GetMapping("/filters/by-sector")
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<Page<KnowledgeBaseRecordResponseDTO>> getRecordsBySector(
            @RequestParam("sector") String sector,
            Pageable pageable
    ) {
        return ResponseEntity.ok(service.getRecordsBySector(sector, pageable));
    }

    /**
     * Nuevo: dado un servicio, retorna los registros completos asociados a ese servicio.
     * GET /api/v1/knowledge-base/filters/by-servicio?servicio=NOMBRE_SERVICIO&page=0&size=20
     */
    @GetMapping("/filters/by-servicio")
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<Page<KnowledgeBaseRecordResponseDTO>> getRecordsByServicio(
            @RequestParam("servicio") String servicio,
            Pageable pageable
    ) {
        return ResponseEntity.ok(service.getRecordsByServicio(servicio, pageable));
    }

    /**
     * Nuevo: traer todos los sectores disponibles.
     * GET /api/v1/knowledge-base/sectores
     */
    @GetMapping("/sectores")
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<List<String>> getAllSectores() {
        return ResponseEntity.ok(service.getAllSectores());
    }

    /**
     * Nuevo: filtrar por sector y opcionalmente por servicios (array).
     * Si solo sector → retorna registros del sector
     * Si sector + servicios → retorna registros que cumplan sector AND servicios
     * GET /api/v1/knowledge-base/filters/by-sector-and-servicios?sector=SECTOR&servicios=SERVICIO1,SERVICIO2&page=0&size=20
     * o en query: ?sector=SECTOR&servicios=SERVICIO1&servicios=SERVICIO2
     */
    @GetMapping("/filters/by-sector-and-servicios")
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<Page<KnowledgeBaseRecordResponseDTO>> getBySectorAndServicios(
            @RequestParam(value = "sector", required = false) String sector,
            @RequestParam(value = "servicios", required = false) List<String> servicios,
            Pageable pageable
    ) {
        return ResponseEntity.ok(service.getBySectorAndServicios(sector, servicios, pageable));
    }

    /**
     * Nuevo: cargar servicios específicamente para un dropdown/select.
     * Dado un sector, retorna lista de servicios asociados ordenados alfabéticamente.
     * GET /api/v1/knowledge-base/servicios-dropdown?sector=SECTOR_NAME
     */
    @GetMapping("/servicios-dropdown")
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<List<String>> getServiciosDropdownBySector(
            @RequestParam("sector") String sector
    ) {
        return ResponseEntity.ok(service.getServiciosDropdownBySector(sector));
    }

        /**
         * Endpoint de diagnóstico: retorna el registro sin procesar mojibake.
         * Usado para investigar campos vacíos en título y resultado_esperado.
         * GET /api/v1/knowledge-base/{id}/diagnostic
         */
        @GetMapping("/{id}/diagnostic")
        @RequirePermission(Permission.KNOWLEDGE_BASE_VIEW)
        public ResponseEntity<KnowledgeBaseRecordDiagnosticDTO> getDiagnostic(@PathVariable Long id) {
            KnowledgeBaseRecord record = repository.findById(id)
                    .orElseThrow(() -> new com.kraken.exceptions.ResourceNotFoundException("Knowledge base record not found"));
        
            KnowledgeBaseRecordDiagnosticDTO diagnostic = new KnowledgeBaseRecordDiagnosticDTO(
                    record.getId(),
                    record.getSector(),
                    record.getService(),
                    record.getFlow(),
                    record.getTitle(),
                    record.getDescription(),
                    record.getDetail(),
                    record.getTitle() == null,
                    record.getDetail() == null,
                    record.getTitle() != null ? record.getTitle().length() : null,
                    record.getDetail() != null ? record.getDetail().length() : null,
                    record.getCreatedAt(),
                    record.getUpdatedAt()
            );
        
            return ResponseEntity.ok(diagnostic);
        }
}
