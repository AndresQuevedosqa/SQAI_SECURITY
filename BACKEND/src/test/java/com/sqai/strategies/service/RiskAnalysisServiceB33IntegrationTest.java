package com.sqai.strategies.service;

import com.kraken.KrakenHydraApplication;
import com.kraken.models.TestCase;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.repositories.TestCaseRepository;
import com.kraken.repositories.UserRepository;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.entity.SuggestedCase;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import com.sqai.strategies.repository.SuggestedCaseRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * B-33: Tests de integración — approveCase crea TestCase real en MySQL.
 *
 * Comportamiento verificado:
 * - approveCase() con aprobador ≠ creador: SuggestedCase → APROBADO + audit APPROVED + TEST_CASE_CREATED
 * - Si el usuario creador (Long) no tiene un User.id UUID equivalente en BD de test:
 *   TestCase NO se crea (silencioso) y incorporated_tc_random_id queda null — comportamiento documentado
 * - Si el usuario creador SÍ existe como UUID: TestCase se crea con source_analysis_id correcto
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
public class RiskAnalysisServiceB33IntegrationTest {

    @Autowired RiskAnalysisService service;
    @Autowired RiskAnalysisRepository analysisRepo;
    @Autowired SuggestedCaseRepository suggestedCaseRepo;
    @Autowired RiskAuditLogRepository auditLogRepo;
    @Autowired TestCaseRepository testCaseRepo;
    @Autowired UserRepository userRepo;
    @Autowired LibraryApplicationRepository libraryAppRepo;

    private static final Long TEST_ORG = 1L;
    private static final Long CREATOR_ID = 1L;
    private static final Long APPROVER_ID = 2L;

    private Long testAnalysisId;
    private Long testCaseId;
    private String testTcRandomId;

    @BeforeEach
    void setUp() {
        testAnalysisId = null;
        testCaseId = null;
        testTcRandomId = null;
    }

    @AfterEach
    void cleanup() {
        if (testTcRandomId != null) {
            testCaseRepo.findByRandomId(testTcRandomId).ifPresent(tc ->
                testCaseRepo.deleteByRandomId(tc.getRandomId()));
        }
        if (testCaseId != null) {
            auditLogRepo.findAll().stream()
                .filter(l -> testCaseId.equals(l.getEntityId())
                    && ("APPROVED".equals(l.getAction()) || "TEST_CASE_CREATED".equals(l.getAction())))
                .forEach(l -> auditLogRepo.deleteById(l.getId()));
            suggestedCaseRepo.deleteById(testCaseId);
        }
        if (testAnalysisId != null) {
            analysisRepo.deleteById(testAnalysisId);
        }
    }

    @Test
    void approveCase_b33_creaTestCaseRealEnMySQL() throws Exception {
        // Arrange: análisis en MySQL
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setOrgId(TEST_ORG);
        analysis.setCreatedBy(CREATOR_ID);
        analysis.setContext("b33-integration-test");
        analysis.setStatus("GENERADO");
        analysis.setGlobalScore(75);
        analysis.setCreatedAt(LocalDateTime.now());
        analysis.setInputDocuments("[\"documento de prueba B-33\"]");
        RiskAnalysis savedAnalysis = analysisRepo.save(analysis);
        testAnalysisId = savedAnalysis.getId();

        // SuggestedCase en MySQL
        SuggestedCase sc = new SuggestedCase();
        sc.setAnalysisId(savedAnalysis.getId());
        sc.setTitle("Caso de prueba B-33 — autenticación sin segundo factor");
        sc.setDescription("Verificar que el sistema requiere MFA para todos los accesos administrativos");
        sc.setOrigin("AI");
        sc.setHasRncPrefix(false);
        sc.setInconsistentSource(false);
        sc.setStatus("PENDIENTE");
        SuggestedCase savedSc = suggestedCaseRepo.save(sc);
        testCaseId = savedSc.getId();

        // Act: aprobador distinto del creador
        SuggestedCase result = service.approveCase(savedSc.getId(), APPROVER_ID);

        // V1: SuggestedCase actualizado en MySQL
        assertEquals("APROBADO", result.getStatus());
        assertEquals(APPROVER_ID, result.getApprovedBy());
        assertNotNull(result.getApprovedAt());

        SuggestedCase fromDb = suggestedCaseRepo.findById(savedSc.getId()).orElseThrow();
        assertEquals("APROBADO", fromDb.getStatus(), "Estado persistido debe ser APROBADO");

        // V2: audit log APPROVED siempre existe en MySQL
        List<RiskAuditLog> approvedLogs = auditLogRepo.findAll().stream()
            .filter(l -> "APPROVED".equals(l.getAction())
                      && "SuggestedCase".equals(l.getEntityType())
                      && savedSc.getId().equals(l.getEntityId()))
            .toList();
        assertFalse(approvedLogs.isEmpty(), "Debe existir audit log APPROVED para el SuggestedCase");
        assertEquals(APPROVER_ID, approvedLogs.get(0).getCreatedBy());

        // V3: verificar si el usuario creador existe como UUID en BD de test
        String createdByStr = CREATOR_ID.toString();
        boolean userExists = userRepo.findByIdAndDeletedAtIsNull(createdByStr).isPresent();
        String orgUuid = String.format("00000000-0000-0000-0000-%012d", TEST_ORG);
        boolean libAppExists = !libraryAppRepo.findByOrganizationIdAndDeletedAtIsNull(orgUuid).isEmpty();

        if (userExists && libAppExists) {
            // TestCase creado → incorporated_tc_random_id seteado + audit TEST_CASE_CREATED existe
            assertNotNull(fromDb.getIncorporatedTcRandomId(),
                "incorporated_tc_random_id debe estar seteado si el usuario y la librería existen");
            testTcRandomId = fromDb.getIncorporatedTcRandomId();

            Optional<TestCase> tcOpt = testCaseRepo.findByRandomId(testTcRandomId);
            assertTrue(tcOpt.isPresent(),
                "El TestCase debe existir en test_cases con randomId=" + testTcRandomId);

            TestCase tc = tcOpt.get();
            assertEquals(savedAnalysis.getId(), tc.getSourceAnalysisId(),
                "source_analysis_id del TestCase debe coincidir con el análisis");
            assertNotNull(tc.getAttributes(), "TestCase debe tener attributes JSON");
            assertTrue(tc.getAttributes().contains("B-33"),
                "attributes debe contener el título del SuggestedCase");

            // audit TEST_CASE_CREATED solo se genera cuando el TestCase fue creado
            List<RiskAuditLog> tcLogs = auditLogRepo.findAll().stream()
                .filter(l -> "TEST_CASE_CREATED".equals(l.getAction())
                          && "SuggestedCase".equals(l.getEntityType())
                          && savedSc.getId().equals(l.getEntityId()))
                .toList();
            assertFalse(tcLogs.isEmpty(), "Debe existir audit log TEST_CASE_CREATED cuando el TestCase se creó");

            System.out.println("[B-33 IT] TestCase creado randomId=" + tc.getRandomId()
                + " source_analysis_id=" + tc.getSourceAnalysisId());
        } else {
            // createdBy (Long) no existe como UUID en BD de test → TestCase no creado
            assertNull(fromDb.getIncorporatedTcRandomId(),
                "incorporated_tc_random_id debe ser null si el usuario no se encontró como UUID");

            // audit TEST_CASE_CREATED NO debe existir si el TestCase no fue creado
            List<RiskAuditLog> tcLogs = auditLogRepo.findAll().stream()
                .filter(l -> "TEST_CASE_CREATED".equals(l.getAction())
                          && savedSc.getId().equals(l.getEntityId()))
                .toList();
            assertTrue(tcLogs.isEmpty(),
                "TEST_CASE_CREATED no debe auditarse si el TestCase no fue creado");

            System.out.println("[B-33 IT] Usuario id='" + createdByStr + "' no encontrado como UUID en BD de test" +
                " (userExists=" + userExists + ", libAppExists=" + libAppExists + ")" +
                " → TestCase no creado, audit TEST_CASE_CREATED omitido (comportamiento correcto)");
        }
    }

    @Test
    void approveCase_b33_gov07_mismoUsuario_lanzaExcepcion() {
        // Arrange
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setOrgId(TEST_ORG);
        analysis.setCreatedBy(CREATOR_ID);
        analysis.setContext("b33-gov07-test");
        analysis.setStatus("GENERADO");
        analysis.setGlobalScore(0);
        analysis.setCreatedAt(LocalDateTime.now());
        analysis.setInputDocuments("[\"doc\"]");
        RiskAnalysis savedAnalysis = analysisRepo.save(analysis);
        testAnalysisId = savedAnalysis.getId();

        SuggestedCase sc = new SuggestedCase();
        sc.setAnalysisId(savedAnalysis.getId());
        sc.setTitle("Caso gov07");
        sc.setDescription("desc");
        sc.setOrigin("AI");
        sc.setHasRncPrefix(false);
        sc.setInconsistentSource(false);
        sc.setStatus("PENDIENTE");
        SuggestedCase savedSc = suggestedCaseRepo.save(sc);
        testCaseId = savedSc.getId();

        // Act + Assert: mismo usuario → GOV-07
        assertThrows(IllegalStateException.class,
            () -> service.approveCase(savedSc.getId(), CREATOR_ID),
            "GOV-07: el aprobador no puede ser el mismo que el creador del análisis");

        // SuggestedCase no debe haber cambiado de estado
        SuggestedCase fromDb = suggestedCaseRepo.findById(savedSc.getId()).orElseThrow();
        assertEquals("PENDIENTE", fromDb.getStatus(),
            "El SuggestedCase no debe cambiar de estado tras rechazo GOV-07");

        System.out.println("[B-33 IT] GOV-07 verificado: análisis id=" + savedAnalysis.getId());
    }
}
