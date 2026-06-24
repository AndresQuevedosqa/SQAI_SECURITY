package com.sqai.strategies.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.models.LibraryApplication;
import com.kraken.models.TestCase;
import com.kraken.models.User;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.repositories.TestCaseRepository;
import com.kraken.repositories.UserRepository;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.SuggestedCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * B-33: crea un TestCase en test_cases a partir de un SuggestedCase aprobado.
 * No requiere SecurityUtils — se ejecuta fuera de contexto HTTP (pipeline de aprobación).
 */
@Service
public class RiskTestCaseService {

    private static final Logger log = LoggerFactory.getLogger(RiskTestCaseService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final TestCaseRepository testCaseRepository;
    private final UserRepository userRepository;
    private final LibraryApplicationRepository libraryApplicationRepository;

    public RiskTestCaseService(TestCaseRepository testCaseRepository,
                               UserRepository userRepository,
                               LibraryApplicationRepository libraryApplicationRepository) {
        this.testCaseRepository = testCaseRepository;
        this.userRepository = userRepository;
        this.libraryApplicationRepository = libraryApplicationRepository;
    }

    /**
     * Crea un TestCase vinculado al SuggestedCase aprobado.
     * REQUIRES_NEW: si falla (usuario o LibraryApp no encontrados), solo esta transacción
     * se revierte — la transacción del llamador (approveCase) sigue activa.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public TestCase createFromSuggestedCase(SuggestedCase sc, RiskAnalysis analysis) {
        if (analysis.getCreatedBy() == null) {
            throw new IllegalArgumentException("analysis.createdBy es nulo — no se puede crear TestCase");
        }

        String createdByStr = analysis.getCreatedBy().toString();
        User creator = userRepository.findByIdAndDeletedAtIsNull(createdByStr)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Usuario no encontrado con id='" + createdByStr + "' — " +
                        "analysis.createdBy (Long) no coincide con User.id (UUID)"));

        String orgUuid = toOrgUuid(analysis.getOrgId());
        List<LibraryApplication> apps = libraryApplicationRepository
                .findByOrganizationIdAndDeletedAtIsNull(orgUuid);
        if (apps.isEmpty()) {
            throw new IllegalArgumentException(
                    "Sin LibraryApplication activa para orgId=" + analysis.getOrgId() +
                    " (uuid=" + orgUuid + ")");
        }
        LibraryApplication libraryApp = apps.get(0);

        String attributes = buildAttributes(sc.getTitle(), sc.getDescription());

        TestCase tc = new TestCase();
        tc.setRandomId(UUID.randomUUID().toString());
        tc.syncIds();
        tc.setAttributes(attributes);
        tc.setCreatedBy(creator);
        tc.setLibraryApplication(libraryApp);
        tc.setSourceAnalysisId(analysis.getId());

        TestCase saved = testCaseRepository.save(tc);
        log.info("[B-33] TestCase creado id={} desde SuggestedCase id={} análisis id={}",
                saved.getRandomId(), sc.getId(), analysis.getId());
        return saved;
    }

    private String buildAttributes(String title, String description) {
        try {
            Map<String, String> map = new LinkedHashMap<>();
            map.put("title", title != null ? title : "");
            map.put("description", description != null ? description : "");
            return MAPPER.writeValueAsString(map);
        } catch (Exception e) {
            return "{\"title\":\"\",\"description\":\"\"}";
        }
    }

    private static String toOrgUuid(Long orgId) {
        return String.format("00000000-0000-0000-0000-%012d", orgId);
    }
}
