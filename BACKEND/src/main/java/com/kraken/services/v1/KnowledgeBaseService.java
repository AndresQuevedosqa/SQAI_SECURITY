package com.kraken.services.v1;

import com.kraken.dto.requests.v1.KnowledgeBaseRecordUpdateRequestDTO;
import com.kraken.dto.responses.v1.KnowledgeBaseFiltersResponseDTO;
import com.kraken.dto.responses.v1.KnowledgeBaseRecordResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.KnowledgeBaseRecord;
import com.kraken.repositories.KnowledgeBaseRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class KnowledgeBaseService implements KnowledgeBaseServiceInterface {

    private final KnowledgeBaseRecordRepository repository;

    @Override
    @Transactional(readOnly = true)
    public Page<KnowledgeBaseRecordResponseDTO> getAll(String sector, String servicio, String flujo, String query, Pageable pageable) {
        return repository.searchIncludingDeleted(normalize(sector), normalize(servicio), normalize(flujo), normalize(query), pageable)
                .map(this::map);
    }

    @Override
    @Transactional(readOnly = true)
    public KnowledgeBaseRecordResponseDTO getById(Long id) {
        KnowledgeBaseRecord entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Knowledge base record not found"));
        return map(entity);
    }

    @Override
    @Transactional
    public KnowledgeBaseRecordResponseDTO update(Long id, KnowledgeBaseRecordUpdateRequestDTO request) {
        KnowledgeBaseRecord entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Knowledge base record not found"));

        if (entity.getDeletedAt() != null) {
            throw new ResourceNotFoundException("Knowledge base record not found");
        }

        if (request == null) {
            return map(entity);
        }

        String targetSector = entity.getSector();
        String targetServicio = entity.getService();

        if (request.sector() != null) {
            targetSector = normalizeRequiredForUpdate(request.sector(), "sector");
        }

        if (request.servicio() != null) {
            targetServicio = normalizeRequiredForUpdate(request.servicio(), "servicio");
        }

        if (request.sector() != null || request.servicio() != null) {
            validateServicioBySector(targetSector, targetServicio);
            entity.setSector(targetSector);
            entity.setService(targetServicio);
        }

        if (request.flujo() != null) {
            entity.setFlow(normalizeOptionalForUpdate(request.flujo()));
        }

        if (request.titulo() != null) {
            entity.setTitle(normalizeOptionalForUpdate(request.titulo()));
        }

        if (request.resumenDescripcion() != null) {
            entity.setDescription(normalizeOptionalForUpdate(request.resumenDescripcion()));
        }

        if (request.testStandardTransversal() != null) {
            entity.setTestStandardTransversal(normalizeOptionalForUpdate(request.testStandardTransversal()));
        }

        if (request.outputTypeFormat() != null) {
            entity.setOutputTypeFormat(normalizeOptionalForUpdate(request.outputTypeFormat()));
        }

        if (request.detail() != null) {
            entity.setDetail(normalizeOptionalForUpdate(request.detail()));
        }

        if (request.testType() != null) {
            entity.setTestType(normalizeOptionalForUpdate(request.testType()));
        }

        if (request.isApprove() != null) {
            entity.setApprove(request.isApprove());
        }

        if (request.approvedBy() != null) {
            entity.setApprovedBy(normalizeOptionalForUpdate(request.approvedBy()));
        }

        if (request.sourceTestCaseId() != null) {
            entity.setSourceTestCaseId(normalizeOptionalForUpdate(request.sourceTestCaseId()));
        }

        return map(repository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public KnowledgeBaseFiltersResponseDTO getFilters() {
        return new KnowledgeBaseFiltersResponseDTO(
                repository.findDistinctSectores(),
                repository.findDistinctServicios(),
                repository.findDistinctFlujos()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KnowledgeBaseRecordResponseDTO> getByTestEstandard(String testEstandard, Pageable pageable) {
        if (testEstandard == null || testEstandard.trim().isEmpty()) {
            return Page.empty(pageable);
        }
        return repository.findByTestEstandard(testEstandard.trim(), pageable).map(this::map);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getServiciosBySector(String sector) {
        String normalizedSector = normalize(sector);
        if (normalizedSector == null) {
            return List.of();
        }
        return repository.findServiciosBySector(normalizedSector);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getSectoresByServicio(String servicio) {
        String normalizedServicio = normalize(servicio);
        if (normalizedServicio == null) {
            return List.of();
        }
        return repository.findSectoresByServicio(normalizedServicio);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KnowledgeBaseRecordResponseDTO> getRecordsBySector(String sector, Pageable pageable) {
        String normalizedSector = normalize(sector);
        if (normalizedSector == null) {
            return Page.empty(pageable);
        }
        return repository.search(normalizedSector, null, null, null, pageable)
                .map(this::map);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KnowledgeBaseRecordResponseDTO> getRecordsByServicio(String servicio, Pageable pageable) {
        String normalizedServicio = normalize(servicio);
        if (normalizedServicio == null) {
            return Page.empty(pageable);
        }
        return repository.search(null, normalizedServicio, null, null, pageable)
                .map(this::map);
    }

    private String normalize(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private String normalizeRequiredForUpdate(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("El campo '" + fieldName + "' no puede estar vacío");
        }
        return value.trim();
    }

    private String normalizeOptionalForUpdate(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void validateServicioBySector(String sector, String servicio) {
        List<String> serviciosDisponibles = repository.findServiciosBySector(sector);
        boolean servicioValido = serviciosDisponibles.stream()
                .anyMatch(s -> s != null && s.equalsIgnoreCase(servicio));

        if (!servicioValido) {
            String sugeridos = serviciosDisponibles.stream()
                    .filter(s -> s != null && !s.isBlank())
                    .sorted(Comparator.comparing(String::toLowerCase))
                    .limit(10)
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("sin servicios disponibles");
            throw new IllegalArgumentException(
                    "El servicio '" + servicio + "' no está asociado al sector '" + sector + "'. " +
                            "Servicios válidos: " + sugeridos
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getAllSectores() {
        return repository.findDistinctSectores();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KnowledgeBaseRecordResponseDTO> getBySectorAndServicios(String sector, List<String> servicios, Pageable pageable) {
        String normalizedSector = normalize(sector);
        List<String> normalizedServicios = servicios != null && !servicios.isEmpty() 
                ? servicios.stream()
                        .filter(s -> s != null && !s.trim().isEmpty())
                        .map(String::trim)
                        .toList()
                : null;
        
        // Si no hay sector ni servicios, retorna todos
        if (normalizedSector == null && (normalizedServicios == null || normalizedServicios.isEmpty())) {
            return repository.search(null, null, null, null, pageable).map(this::map);
        }
        
        // Si solo hay sector, usa la búsqueda existente
        if (normalizedSector != null && (normalizedServicios == null || normalizedServicios.isEmpty())) {
            return repository.search(normalizedSector, null, null, null, pageable).map(this::map);
        }
        
        // Si solo hay servicios (sin sector), busca en todos los registros que coincidan con alguno de los servicios
        if (normalizedSector == null && normalizedServicios != null && !normalizedServicios.isEmpty()) {
            return repository.findBySectorAndServiciosIn(null, normalizedServicios, pageable).map(this::map);
        }
        
        // Si hay sector Y servicios, busca registros del sector que tengan uno de los servicios
        return repository.findBySectorAndServiciosIn(normalizedSector, normalizedServicios, pageable).map(this::map);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getServiciosDropdownBySector(String sector) {
        String normalizedSector = normalize(sector);
        if (normalizedSector == null) {
            return List.of();
        }
        return repository.findServiciosBySector(normalizedSector);
    }

    private KnowledgeBaseRecordResponseDTO map(KnowledgeBaseRecord e) {
        return new KnowledgeBaseRecordResponseDTO(
                e.getId(),
                repairMojibake(e.getSector()),
                repairMojibake(e.getService()),
                repairMojibake(e.getFlow()),
                repairMojibake(e.getTitle()),
                repairMojibake(e.getDescription()),
                e.isSynced(),
                e.getSyncedAt(),
                repairMojibake(e.getTestStandardTransversal()),
                repairMojibake(e.getOutputTypeFormat()),
                repairMojibake(e.getDetail()),
                repairMojibake(e.getTestType()),
                e.isApprove(),
                e.getApprovedBy(),
                e.getSourceTestCaseId(),
                e.getDeletedAt(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }

    /**
     * Repairs common mojibake patterns such as "IdentificaciÃ³n" -> "Identificación".
     * This is a response-level safeguard while source data is normalized in DB/seed files.
     */
    private String repairMojibake(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }

        // Avoid corrupting already-correct text; only attempt conversion when typical mojibake markers exist.
        if (!looksLikeMojibake(value)) {
            return value;
        }

        String isoFixed = new String(value.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
        if (looksBetter(value, isoFixed)) {
            return isoFixed;
        }

        String winFixed = new String(value.getBytes(Charset.forName("windows-1252")), StandardCharsets.UTF_8);
        if (looksBetter(value, winFixed)) {
            return winFixed;
        }

        return value;
    }

    private boolean looksLikeMojibake(String value) {
        return value.contains("Ã") || value.contains("Â") || value.contains("â");
    }

    private boolean looksBetter(String original, String candidate) {
        return scoreMojibakeMarkers(candidate) < scoreMojibakeMarkers(original);
    }

    private int scoreMojibakeMarkers(String value) {
        int score = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == 'Ã' || c == 'Â' || c == 'â') {
                score++;
            }
        }
        return score;
    }
}
