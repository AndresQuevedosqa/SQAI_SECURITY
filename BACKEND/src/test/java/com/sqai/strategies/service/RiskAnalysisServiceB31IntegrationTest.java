package com.sqai.strategies.service;

import com.kraken.KrakenHydraApplication;
import com.sqai.strategies.dto.EditRiskDTO;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.entity.SuggestedCase;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import com.sqai.strategies.repository.RiskItemRepository;
import com.sqai.strategies.repository.SuggestedCaseRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * B-31: Tests de integración contra MySQL real.
 *
 * Comportamiento verificado:
 * - retry(): análisis FALLIDO → nuevo EN_PROGRESO persiste en BD
 * - retry(): análisis no FALLIDO → IllegalStateException, BD sin cambios
 * - recalculate(): original → RECALCULADO, nuevo → EN_PROGRESO en BD
 * - editRisk(): campos actualizados + audit EDITED en BD
 * - discardRisk(): status RECHAZADO + audit DISCARDED en BD
 * - rejectCase(): status RECHAZADO + audit REJECTED en BD
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
public class RiskAnalysisServiceB31IntegrationTest {

    @Autowired RiskAnalysisService service;
    @Autowired RiskAnalysisRepository analysisRepo;
    @Autowired RiskAuditLogRepository auditLogRepo;
    @Autowired RiskItemRepository riskItemRepo;
    @Autowired SuggestedCaseRepository suggestedCaseRepo;

    private static final Long TEST_ORG = 1L;
    private static final Long TEST_CREATED_BY = 1L;

    private final List<Long> analysisToDelete = new ArrayList<>();
    private final List<Long> riskItemsToDelete = new ArrayList<>();
    private final List<Long> suggestedCasesToDelete = new ArrayList<>();

    @BeforeEach
    void setUp() {
        analysisToDelete.clear();
        riskItemsToDelete.clear();
        suggestedCasesToDelete.clear();
    }

    @AfterEach
    void cleanup() {
        suggestedCasesToDelete.forEach(id -> {
            auditLogRepo.findAll().stream()
                .filter(l -> id.equals(l.getEntityId())
                    && "SuggestedCase".equals(l.getEntityType()))
                .forEach(l -> auditLogRepo.deleteById(l.getId()));
            suggestedCaseRepo.deleteById(id);
        });
        riskItemsToDelete.forEach(id -> {
            auditLogRepo.findAll().stream()
                .filter(l -> id.equals(l.getEntityId())
                    && "RiskItem".equals(l.getEntityType()))
                .forEach(l -> auditLogRepo.deleteById(l.getId()));
            riskItemRepo.deleteById(id);
        });
        analysisToDelete.forEach(id -> {
            auditLogRepo.findAll().stream()
                .filter(l -> id.equals(l.getEntityId())
                    && "RiskAnalysis".equals(l.getEntityType()))
                .forEach(l -> auditLogRepo.deleteById(l.getId()));
            analysisRepo.deleteById(id);
        });
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    private RiskAnalysis crearAnalisis(String status) {
        RiskAnalysis a = new RiskAnalysis();
        a.setOrgId(TEST_ORG);
        a.setCreatedBy(TEST_CREATED_BY);
        a.setContext("b31-integration-test");
        a.setStatus(status);
        a.setGlobalScore(0);
        a.setCreatedAt(LocalDateTime.now());
        a.setInputDocuments("[\"documento B-31 integración\"]");
        RiskAnalysis saved = analysisRepo.save(a);
        analysisToDelete.add(saved.getId());
        return saved;
    }

    private RiskItem crearRiskItem(Long analysisId) {
        RiskItem ri = new RiskItem();
        ri.setAnalysisId(analysisId);
        ri.setName("Riesgo B-31 test");
        ri.setDescription("Descripción de riesgo");
        ri.setImpact("Alto impacto");
        ri.setCategories("[\"Seguridad\"]");
        ri.setLevel("ALTO");
        ri.setSortOrder(1);
        ri.setStatus("ACTIVO");
        RiskItem saved = riskItemRepo.save(ri);
        riskItemsToDelete.add(saved.getId());
        return saved;
    }

    private SuggestedCase crearSuggestedCase(Long analysisId) {
        SuggestedCase sc = new SuggestedCase();
        sc.setAnalysisId(analysisId);
        sc.setTitle("Caso B-31 test");
        sc.setDescription("Descripción del caso");
        sc.setOrigin("AI");
        sc.setHasRncPrefix(false);
        sc.setInconsistentSource(false);
        sc.setStatus("PENDIENTE");
        SuggestedCase saved = suggestedCaseRepo.save(sc);
        suggestedCasesToDelete.add(saved.getId());
        return saved;
    }

    // ── retry ──────────────────────────────────────────────────────────────────

    @Test
    void retry_b31_analisisFallido_creaNewAnalisisEnProgreso() {
        RiskAnalysis fallido = crearAnalisis("FALLIDO");
        fallido.setErrorMessage("Error de conexión N8N");
        analysisRepo.save(fallido);

        RiskAnalysis nuevo = service.retry(fallido.getId());

        // El nuevo análisis se programa para ejecutarse — registrar para cleanup
        analysisToDelete.add(nuevo.getId());

        // V1: nuevo análisis creado en BD con status EN_PROGRESO
        RiskAnalysis fromDb = analysisRepo.findById(nuevo.getId()).orElseThrow();
        assertEquals("EN_PROGRESO", fromDb.getStatus(),
            "El nuevo análisis debe quedar EN_PROGRESO en BD");

        // V2: preserva los documentos originales (GAP-01: no re-sube archivos)
        assertEquals(fallido.getInputDocuments(), fromDb.getInputDocuments(),
            "El nuevo análisis debe conservar los input_documents del original");

        // V3: preserva contexto y org
        assertEquals(fallido.getOrgId(), fromDb.getOrgId());
        assertEquals(fallido.getCreatedBy(), fromDb.getCreatedBy());
        assertEquals(fallido.getContext(), fromDb.getContext());

        // V4: el análisis original permanece FALLIDO (no se modifica)
        RiskAnalysis originalDb = analysisRepo.findById(fallido.getId()).orElseThrow();
        assertEquals("FALLIDO", originalDb.getStatus(),
            "El análisis original debe permanecer FALLIDO");

        System.out.println("[B-31 IT] retry: original=" + fallido.getId()
            + " → nuevo=" + nuevo.getId() + " status=" + fromDb.getStatus());
    }

    @Test
    void retry_b31_noFallido_lanzaIllegalStateYNoCreaAnalisis() {
        RiskAnalysis generado = crearAnalisis("GENERADO");

        long countAntes = analysisRepo.count();

        assertThrows(IllegalStateException.class, () -> service.retry(generado.getId()),
            "CA-16: retry solo permitido desde estado FALLIDO");

        // BD no debe haber cambiado
        long countDespues = analysisRepo.count();
        assertEquals(countAntes, countDespues,
            "No debe crearse ningún análisis nuevo cuando retry es rechazado");

        // El análisis original sigue GENERADO
        assertEquals("GENERADO",
            analysisRepo.findById(generado.getId()).orElseThrow().getStatus());

        System.out.println("[B-31 IT] retry rechazado correctamente para estado GENERADO");
    }

    // ── recalculate ────────────────────────────────────────────────────────────

    @Test
    void recalculate_b31_cualquierEstado_marcaRecalculadoYCreaNewAnalisis() {
        RiskAnalysis original = crearAnalisis("GENERADO");

        RiskAnalysis nuevo = service.recalculate(original.getId());
        analysisToDelete.add(nuevo.getId());

        // V1: original queda RECALCULADO en BD
        RiskAnalysis originalDb = analysisRepo.findById(original.getId()).orElseThrow();
        assertEquals("RECALCULADO", originalDb.getStatus(),
            "El análisis original debe quedar RECALCULADO en BD");

        // V2: nuevo análisis creado EN_PROGRESO en BD
        RiskAnalysis nuevoDb = analysisRepo.findById(nuevo.getId()).orElseThrow();
        assertEquals("EN_PROGRESO", nuevoDb.getStatus(),
            "El nuevo análisis debe quedar EN_PROGRESO en BD");

        // V3: nuevo preserva input_documents del original
        assertEquals(original.getInputDocuments(), nuevoDb.getInputDocuments(),
            "El nuevo análisis debe preservar los input_documents");
        assertEquals(original.getOrgId(), nuevoDb.getOrgId());
        assertEquals(original.getCreatedBy(), nuevoDb.getCreatedBy());

        System.out.println("[B-31 IT] recalculate: original=" + original.getId()
            + "→RECALCULADO, nuevo=" + nuevo.getId() + "→EN_PROGRESO");
    }

    // ── editRisk ───────────────────────────────────────────────────────────────

    @Test
    void editRisk_b31_actualizaCamposYAuditaEnMySQL() {
        RiskAnalysis analysis = crearAnalisis("GENERADO");
        RiskItem risk = crearRiskItem(analysis.getId());

        EditRiskDTO dto = new EditRiskDTO();
        dto.setName("Nombre editado B-31");
        dto.setDescription("Descripción actualizada");
        dto.setImpact("Impacto revisado");
        dto.setLevel("MEDIO");
        dto.setUpdatedBy(TEST_CREATED_BY);

        RiskItem result = service.editRisk(risk.getId(), dto);

        // V1: campos actualizados en retorno
        assertEquals("Nombre editado B-31", result.getName());
        assertEquals("Descripción actualizada", result.getDescription());
        assertEquals("MEDIO", result.getLevel());
        assertNotNull(result.getUpdatedAt());

        // V2: persistidos en BD real
        RiskItem fromDb = riskItemRepo.findById(risk.getId()).orElseThrow();
        assertEquals("Nombre editado B-31", fromDb.getName(),
            "El nombre debe estar persistido en MySQL");
        assertEquals("MEDIO", fromDb.getLevel(),
            "El nivel debe estar persistido en MySQL");

        // V3: audit log EDITED en BD
        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> "EDITED".equals(l.getAction())
                      && "RiskItem".equals(l.getEntityType())
                      && risk.getId().equals(l.getEntityId()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log EDITED en MySQL");
        assertEquals(TEST_CREATED_BY, logs.get(0).getCreatedBy());
        assertEquals(TEST_ORG, logs.get(0).getOrgId());

        System.out.println("[B-31 IT] editRisk verificado: riskId=" + risk.getId()
            + " audit EDITED en BD");
    }

    @Test
    void editRisk_b31_notFound_lanzaIllegalArgument() {
        assertThrows(IllegalArgumentException.class,
            () -> service.editRisk(999999L, new EditRiskDTO()));
    }

    // ── discardRisk ────────────────────────────────────────────────────────────

    @Test
    void discardRisk_b31_marcaRechazadoYAuditaEnMySQL() {
        RiskAnalysis analysis = crearAnalisis("GENERADO");
        RiskItem risk = crearRiskItem(analysis.getId());

        RiskItem result = service.discardRisk(risk.getId());

        // V1: status RECHAZADO en retorno
        assertEquals("RECHAZADO", result.getStatus());
        assertNotNull(result.getUpdatedAt());

        // V2: persistido en BD
        RiskItem fromDb = riskItemRepo.findById(risk.getId()).orElseThrow();
        assertEquals("RECHAZADO", fromDb.getStatus(),
            "El estado RECHAZADO debe persistir en MySQL");

        // V3: audit log DISCARDED en BD
        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> "DISCARDED".equals(l.getAction())
                      && "RiskItem".equals(l.getEntityType())
                      && risk.getId().equals(l.getEntityId()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log DISCARDED en MySQL");
        assertEquals(TEST_ORG, logs.get(0).getOrgId());

        System.out.println("[B-31 IT] discardRisk verificado: riskId=" + risk.getId()
            + " audit DISCARDED en BD");
    }

    @Test
    void discardRisk_b31_notFound_lanzaIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> service.discardRisk(999999L));
    }

    // ── rejectCase ─────────────────────────────────────────────────────────────

    @Test
    void rejectCase_b31_marcaRechazadoYAuditaEnMySQL() {
        RiskAnalysis analysis = crearAnalisis("GENERADO");
        SuggestedCase sc = crearSuggestedCase(analysis.getId());

        SuggestedCase result = service.rejectCase(sc.getId());

        // V1: status RECHAZADO en retorno
        assertEquals("RECHAZADO", result.getStatus());

        // V2: persistido en BD
        SuggestedCase fromDb = suggestedCaseRepo.findById(sc.getId()).orElseThrow();
        assertEquals("RECHAZADO", fromDb.getStatus(),
            "El estado RECHAZADO del SuggestedCase debe persistir en MySQL");

        // V3: audit log REJECTED en BD
        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> "REJECTED".equals(l.getAction())
                      && "SuggestedCase".equals(l.getEntityType())
                      && sc.getId().equals(l.getEntityId()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log REJECTED en MySQL");
        assertEquals(TEST_ORG, logs.get(0).getOrgId());
        assertEquals(TEST_CREATED_BY, logs.get(0).getCreatedBy());

        System.out.println("[B-31 IT] rejectCase verificado: caseId=" + sc.getId()
            + " audit REJECTED en BD");
    }

    @Test
    void rejectCase_b31_notFound_lanzaIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> service.rejectCase(999999L));
    }

    // ── no-regresión B-33 ──────────────────────────────────────────────────────

    @Test
    void noRegresion_b33_testCasesExistentesConSourceAnalysisIdNull_noAfectados() {
        // Crea un RiskItem y un SuggestedCase con el pipeline normal —
        // verifica que registros existentes sin source_analysis_id no se ven afectados
        // por las nuevas columnas (nullable, sin FK restrictiva).
        RiskAnalysis analysis = crearAnalisis("GENERADO");
        RiskItem risk = crearRiskItem(analysis.getId());
        SuggestedCase sc = crearSuggestedCase(analysis.getId());

        // Los registros deben leerse sin errores aunque source_analysis_id sea null
        RiskItem riskDb = riskItemRepo.findById(risk.getId()).orElseThrow();
        SuggestedCase scDb = suggestedCaseRepo.findById(sc.getId()).orElseThrow();

        assertNotNull(riskDb, "RiskItem sin source_analysis_id debe leerse sin error");
        assertNull(scDb.getIncorporatedTcRandomId(),
            "incorporated_tc_random_id debe ser null para casos no aprobados");
        assertEquals("PENDIENTE", scDb.getStatus());

        System.out.println("[B-31/B-33 IT] No-regresión: registros sin incorporated_tc_random_id leídos correctamente");
    }
}
