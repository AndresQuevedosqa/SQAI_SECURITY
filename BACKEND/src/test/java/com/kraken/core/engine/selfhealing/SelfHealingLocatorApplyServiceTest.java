package com.kraken.core.engine.selfhealing;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * TST-U-04 — Persistencia diferida y rollback según estado final de script
 *
 * Cubre BE-11, BE-12, BE-13:
 *   - BE-11: locators staged se acumulan en memoria durante la ejecución
 *   - BE-12: en éxito, applyStagedLocators() aplica los healed al .feature y limpia staging
 *   - BE-13: en fallo, staging se descarta con clear() sin tocar el archivo (rollback)
 *
 * Traza: BDD-08, BDD-09; RN-15, RN-16
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TST-U-04 — Persistencia diferida y rollback según estado final de script")
class SelfHealingLocatorApplyServiceTest {

    @Mock
    private SelfHealingLocatorStagingService stagingService;

    private SelfHealingLocatorApplyService applyService;

    /** Ruta que el servicio usa (constante inlinada en producción: /app/features). */
    private static final Path FEATURES_DIR = Paths.get("/app", "features");

    private static final String EXEC_ID   = "exec-tst-u04";
    private static final String TEST_NAME = "LoginTest_TST_U04";

    @BeforeEach
    void setUp() {
        applyService = new SelfHealingLocatorApplyService(stagingService);
    }

    // ─── 1. Sin locators staged ───────────────────────────────────────────────

    @Test
    @DisplayName("Retorna false y no llama clear() cuando no hay locators staged")
    void shouldReturnFalseAndNotClearWhenNoStagedLocators() {
        when(stagingService.getStaged(EXEC_ID)).thenReturn(List.of());

        boolean result = applyService.applyStagedLocators(EXEC_ID);

        assertFalse(result, "Sin locators staged debe retornar false");
        verify(stagingService, never()).clear(any());
    }

    // ─── 2. Archivo no encontrado → false, staging intacto ───────────────────

    @Test
    @DisplayName("Retorna false y NO limpia staging cuando el archivo .feature no existe (file-not-found guard)")
    void shouldReturnFalseAndPreserveStagingWhenFileNotFound() {
        // El archivo /app/features/LoginTest_TST_U04.feature no existe en la máquina de test
        StagedHealedLocator loc = buildStagedLocator("By.id: old-btn", "new-btn");
        when(stagingService.getStaged(EXEC_ID)).thenReturn(List.of(loc));

        boolean result = applyService.applyStagedLocators(EXEC_ID);

        assertFalse(result, "Debe retornar false cuando el archivo no existe");
        verify(stagingService, never()).clear(EXEC_ID);
    }

    // ─── 3. Flujo exitoso: aplicar y limpiar (BE-12) ─────────────────────────

    @Test
    @DisplayName("Reemplaza el locator en el archivo y limpia staging en corrida exitosa (BE-12)")
    void shouldReplaceLocatorInFileAndClearStagingOnSuccess() throws IOException {
        assumeTrue(tryCreateFeaturesDir(),
                "Skipped: sin permisos de escritura en " + FEATURES_DIR);

        Path featureFile = FEATURES_DIR.resolve(TEST_NAME + ".feature");
        Files.writeString(featureFile, "Feature: Login\n  Then I click old-btn");

        try {
            StagedHealedLocator loc = buildStagedLocator("By.id: old-btn", "new-btn");
            when(stagingService.getStaged(EXEC_ID)).thenReturn(List.of(loc));

            boolean result = applyService.applyStagedLocators(EXEC_ID);

            assertTrue(result, "Debe retornar true tras aplicar el locator healed");
            String updated = Files.readString(featureFile);
            assertAll(
                    () -> assertTrue(updated.contains("new-btn"), "El archivo debe contener el locator healed"),
                    () -> assertFalse(updated.contains("old-btn"), "El locator original no debe quedar en el archivo")
            );
            verify(stagingService).clear(EXEC_ID);
        } finally {
            Files.deleteIfExists(featureFile);
        }
    }

    @Test
    @DisplayName("Aplica múltiples locators staged al mismo archivo en una sola pasada")
    void shouldApplyMultipleLocatorReplacementsInSinglePass() throws IOException {
        assumeTrue(tryCreateFeaturesDir(),
                "Skipped: sin permisos de escritura en " + FEATURES_DIR);

        Path featureFile = FEATURES_DIR.resolve(TEST_NAME + ".feature");
        Files.writeString(featureFile,
                "Feature: Multi\n  click old-btn\n  fill old-input\n  submit old-form");

        try {
            List<StagedHealedLocator> locators = List.of(
                    buildStagedLocator("By.id: old-btn",    "new-btn"),
                    buildStagedLocator("By.name: old-input", "new-input"),
                    buildStagedLocator("By.css: old-form",  "new-form")
            );
            when(stagingService.getStaged(EXEC_ID)).thenReturn(locators);

            boolean result = applyService.applyStagedLocators(EXEC_ID);

            assertTrue(result);
            String updated = Files.readString(featureFile);
            assertAll(
                    () -> assertTrue(updated.contains("new-btn")),
                    () -> assertTrue(updated.contains("new-input")),
                    () -> assertTrue(updated.contains("new-form")),
                    () -> assertFalse(updated.contains("old-btn")),
                    () -> assertFalse(updated.contains("old-input")),
                    () -> assertFalse(updated.contains("old-form"))
            );
            verify(stagingService).clear(EXEC_ID);
        } finally {
            Files.deleteIfExists(featureFile);
        }
    }

    @Test
    @DisplayName("No modifica el archivo cuando original == healed, pero sí llama clear()")
    void shouldNotModifyFileWhenLocatorValueUnchangedButClearStaging() throws IOException {
        assumeTrue(tryCreateFeaturesDir(),
                "Skipped: sin permisos de escritura en " + FEATURES_DIR);

        Path featureFile = FEATURES_DIR.resolve(TEST_NAME + ".feature");
        String originalContent = "Feature: NoChange\n  click same-btn";
        Files.writeString(featureFile, originalContent);

        try {
            StagedHealedLocator loc = buildStagedLocator("By.id: same-btn", "same-btn");
            when(stagingService.getStaged(EXEC_ID)).thenReturn(List.of(loc));

            boolean result = applyService.applyStagedLocators(EXEC_ID);

            assertTrue(result, "Retorna true aunque no hubo cambios (archivo encontrado y leído)");
            assertEquals(originalContent, Files.readString(featureFile),
                    "El contenido del archivo no debe haber cambiado");
            verify(stagingService).clear(EXEC_ID);
        } finally {
            Files.deleteIfExists(featureFile);
        }
    }

    @Test
    @DisplayName("No modifica el archivo cuando el valor original del locator no aparece en su contenido")
    void shouldNotModifyFileWhenOriginalLocatorNotFoundInContent() throws IOException {
        assumeTrue(tryCreateFeaturesDir(),
                "Skipped: sin permisos de escritura en " + FEATURES_DIR);

        Path featureFile = FEATURES_DIR.resolve(TEST_NAME + ".feature");
        String originalContent = "Feature: NotFound\n  click other-element";
        Files.writeString(featureFile, originalContent);

        try {
            // "missing-btn" no aparece en el contenido del archivo
            StagedHealedLocator loc = buildStagedLocator("By.id: missing-btn", "replaced-btn");
            when(stagingService.getStaged(EXEC_ID)).thenReturn(List.of(loc));

            boolean result = applyService.applyStagedLocators(EXEC_ID);

            assertTrue(result);
            assertEquals(originalContent, Files.readString(featureFile));
            verify(stagingService).clear(EXEC_ID);
        } finally {
            Files.deleteIfExists(featureFile);
        }
    }

    // ─── extractOriginalLocatorValue (método privado, acceso por reflexión) ───

    @Nested
    @DisplayName("extractOriginalLocatorValue — parsing de distintos formatos de locator")
    class ExtractLocatorValueTests {

        @Test
        @DisplayName("Extrae el valor tras ':' para locators By.id, By.css, By.xpath, By.name")
        void shouldExtractValueAfterColon() throws Exception {
            assertExtract("By.id: my-button",          "my-button");
            assertExtract("By.css: .form-submit",       ".form-submit");
            assertExtract("By.xpath: //div[@id='x']",  "//div[@id='x']");
            assertExtract("By.name: username",          "username");
        }

        @Test
        @DisplayName("Devuelve la cadena completa cuando no contiene ':'")
        void shouldReturnRawStringWhenNoColon() throws Exception {
            assertExtract("plain-locator", "plain-locator");
        }

        @Test
        @DisplayName("Devuelve null para input nulo o blank")
        void shouldReturnNullForNullOrBlankInput() throws Exception {
            assertExtract(null, null);
            assertExtract("", null);
            assertExtract("  ", null);
        }

        @Test
        @DisplayName("Devuelve la cadena completa cuando el ':' está al final (nada después)")
        void shouldReturnFullStringWhenColonIsAtEnd() throws Exception {
            assertExtract("By.id:", "By.id:");
        }

        @Test
        @DisplayName("Usa el primer ':' cuando hay varios (e.g. By.css: div:first-child)")
        void shouldExtractUsingFirstColonWhenMultiple() throws Exception {
            assertExtract("By.css: div:first-child", "div:first-child");
        }

        @Test
        @DisplayName("Recorta espacios en el valor extraído")
        void shouldTrimExtractedValue() throws Exception {
            assertExtract("By.id:    spaced-btn  ", "spaced-btn");
        }
    }

    // ─── Rollback: fallo de ejecución descarta staged sin tocar el archivo ────

    @Nested
    @DisplayName("Rollback: en fallo los staged se descartan sin modificar archivos (BE-13 / RN-16)")
    class RollbackOnFailure {

        private SelfHealingLocatorStagingService realStagingService;

        @BeforeEach
        void setUpReal() {
            realStagingService = new SelfHealingLocatorStagingService();
        }

        @AfterEach
        void cleanUp() {
            realStagingService.clear(EXEC_ID);
            realStagingService.clear("exec-other");
        }

        @Test
        @DisplayName("clear() descarta todos los staged en el camino de fallo (rollback completo)")
        void shouldDiscardAllStagedOnFailurePath() {
            realStagingService.stage(buildStagedLocator(EXEC_ID, "By.id: btn-1",   "new-btn-1"));
            realStagingService.stage(buildStagedLocator(EXEC_ID, "By.css: .form",  "new-form"));
            realStagingService.stage(buildStagedLocator(EXEC_ID, "By.name: input", "new-input"));

            assertTrue(realStagingService.hasStaged(EXEC_ID),
                    "Deben existir locators staged antes del rollback");

            // Camino 'Fail' en EngineExecutor: llama clear() directamente, NO applyStagedLocators()
            realStagingService.clear(EXEC_ID);

            assertFalse(realStagingService.hasStaged(EXEC_ID),
                    "Después del rollback no deben quedar locators staged");
            assertTrue(realStagingService.getStaged(EXEC_ID).isEmpty(),
                    "La lista staged debe estar vacía tras el rollback");
        }

        @Test
        @DisplayName("El rollback de una ejecución no afecta el staging de ejecuciones paralelas")
        void shouldNotAffectOtherExecutionsOnRollback() {
            String otherExecId = "exec-other";
            realStagingService.stage(buildStagedLocator(EXEC_ID,    "By.id: btn-a", "new-a"));
            realStagingService.stage(buildStagedLocator(otherExecId, "By.id: btn-b", "new-b"));

            // exec-tst-u04 falla → rollback
            realStagingService.clear(EXEC_ID);

            assertFalse(realStagingService.hasStaged(EXEC_ID),
                    "exec-tst-u04 debe estar limpia después del rollback");
            assertTrue(realStagingService.hasStaged(otherExecId),
                    "La ejecución paralela debe conservar sus staged intactos");
        }

        @Test
        @DisplayName("Rollback de una ejecución sin staged previo no lanza excepción")
        void shouldNotThrowOnRollbackWithNoStagedLocators() {
            assertDoesNotThrow(() -> realStagingService.clear("exec-never-staged"),
                    "Descart de una ejecución sin staged no debe lanzar excepción");
        }

        @Test
        @DisplayName("Staged de múltiples pasos se acumulan correctamente y se descartan todos en rollback")
        void shouldAccumulateAcrossStepsAndDiscardAllOnRollback() {
            // Simula 5 pasos de healing durante la misma ejecución
            for (int i = 0; i < 5; i++) {
                realStagingService.stage(buildStagedLocator(EXEC_ID,
                        "By.id: btn-" + i, "new-btn-" + i));
            }

            assertEquals(5, realStagingService.getStaged(EXEC_ID).size(),
                    "Deben acumularse 5 locators de 5 pasos distintos");

            // La ejecución falla: rollback completo
            realStagingService.clear(EXEC_ID);

            assertTrue(realStagingService.getStaged(EXEC_ID).isEmpty(),
                    "Todos los staged deben descartarse en el rollback");
        }

        @Test
        @DisplayName("Invariante BE-13: el archivo .feature NO se modifica en el camino de fallo")
        void shouldNotTouchFeatureFileOnFailurePath() throws IOException {
            assumeTrue(tryCreateFeaturesDir(),
                    "Skipped: sin permisos de escritura en " + FEATURES_DIR);

            Path featureFile = FEATURES_DIR.resolve(TEST_NAME + "_rollback.feature");
            String originalContent = "Feature: Rollback\n  click btn-original";
            Files.writeString(featureFile, originalContent);

            try {
                realStagingService.stage(buildStagedLocator(EXEC_ID, "By.id: btn-original", "btn-healed"));

                // Camino de fallo: SOLO clear(), jamás applyStagedLocators()
                realStagingService.clear(EXEC_ID);

                // Verificar que el archivo sigue intacto
                String content = Files.readString(featureFile);
                assertEquals(originalContent, content,
                        "El archivo NO debe modificarse en el camino de fallo (rollback)");
                assertFalse(realStagingService.hasStaged(EXEC_ID),
                        "Staging debe estar vacío después del rollback");
            } finally {
                Files.deleteIfExists(featureFile);
            }
        }
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private StagedHealedLocator buildStagedLocator(String originalLocator, String healedValue) {
        return buildStagedLocator(EXEC_ID, originalLocator, healedValue);
    }

    private StagedHealedLocator buildStagedLocator(String executionId,
                                                    String originalLocator,
                                                    String healedValue) {
        return StagedHealedLocator.builder()
                .executionId(executionId)
                .testAutomationName(TEST_NAME)
                .originalLocator(originalLocator)
                .healedLocatorType("id")
                .healedLocatorValue(healedValue)
                .scoreConfianza(78)
                .source("AI")
                .strategy("HEURISTIC_DOM")
                .stagedAt(LocalDateTime.now())
                .build();
    }

    /** Intenta crear el directorio /app/features. Retorna false si no hay permisos. */
    private boolean tryCreateFeaturesDir() {
        try {
            Files.createDirectories(FEATURES_DIR);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Invoca extractOriginalLocatorValue (private) por reflexión y compara el resultado. */
    private void assertExtract(String input, String expected) throws Exception {
        Method method = SelfHealingLocatorApplyService.class
                .getDeclaredMethod("extractOriginalLocatorValue", String.class);
        method.setAccessible(true);
        Object result = method.invoke(applyService, input);
        assertEquals(expected, result,
                "extractOriginalLocatorValue(\"" + input + "\") debería ser \""
                        + expected + "\"");
    }
}
