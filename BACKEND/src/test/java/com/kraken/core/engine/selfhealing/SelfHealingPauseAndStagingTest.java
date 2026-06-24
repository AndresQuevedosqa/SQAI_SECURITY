package com.kraken.core.engine.selfhealing;

import com.kraken.dto.responses.v1.HealedLocatorDTO;
import com.kraken.dto.responses.v1.SelfHealingResultDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TST-U-03 — Pausa sin selección y no persistencia de cambios
 *
 * Cubre BE-06:
 *   - SelfHealingPauseService: ciclo completo pause → isPaused → resolve
 *   - Ejecución no pausa a otra (aislamiento por executionId)
 *   - Contexto de pausa conserva todos los campos (reason, pendingSelection, timestamp)
 *   - Resolver borra el estado; no se puede consultar después
 *   - SelfHealingLocatorStagingService: no quedan locators staged cuando se limpian
 *   - Invariante crítica: mientras la ejecución está pausada los locators staged NO se aplican
 *     (se verifica que clear/staging son independientes del estado de pausa, simulando
 *      el rollback que hace EngineExecutor al detectar pausa)
 */
@DisplayName("TST-U-03 — Pausa sin selección y no persistencia de cambios")
class SelfHealingPauseAndStagingTest {

    private SelfHealingPauseService pauseService;
    private SelfHealingLocatorStagingService stagingService;

    private static final String EXEC_ID    = "exec-001";
    private static final String EXEC_ID_2  = "exec-002";
    private static final String AUTO_NAME  = "LoginTest";
    private static final String REASON     = "Sin selección de alternativa";

    @BeforeEach
    void setUp() {
        pauseService   = new SelfHealingPauseService();
        stagingService = new SelfHealingLocatorStagingService();
    }

    /** Limpia el mapa estático de SelfHealingLocatorStagingService después de cada test */
    @AfterEach
    void tearDown() {
        stagingService.clear(EXEC_ID);
        stagingService.clear(EXEC_ID_2);
    }

    // ─── helpers ─────────────────────────────────────────────────────────────
    private SelfHealingResultDTO buildPendingResult() {
        return SelfHealingResultDTO.builder()
                .locatorOriginal("By.id: old-btn")
                .alternativas(java.util.List.of(
                        HealedLocatorDTO.builder().tipo("id").valor("new-btn").scoreConfianza(80).build()
                ))
                .build();
    }

    private StagedHealedLocator buildStagedLocator(String executionId) {
        return StagedHealedLocator.builder()
                .executionId(executionId)
                .testAutomationName(AUTO_NAME)
                .originalLocator("By.id: old-btn")
                .healedLocatorType("id")
                .healedLocatorValue("new-btn")
                .scoreConfianza(80)
                .source("AI")
                .strategy("HEALENIUM")
                .stagedAt(LocalDateTime.now())
                .build();
    }

    // ─── Ciclo completo de pausa ──────────────────────────────────────────────
    @Nested
    @DisplayName("Ciclo pause → isPaused → resolve")
    class PauseCycle {

        @Test
        @DisplayName("pause() devuelve un contexto con los datos proporcionados")
        void shouldReturnContextWithSuppliedData() {
            SelfHealingResultDTO pending = buildPendingResult();

            SelfHealingPauseContext ctx = pauseService.pause(EXEC_ID, AUTO_NAME, REASON, pending);

            assertEquals(EXEC_ID,   ctx.getExecutionId());
            assertEquals(AUTO_NAME, ctx.getTestAutomationId());
            assertEquals(REASON,    ctx.getReason());
            assertSame(pending,     ctx.getPendingSelection());
            assertFalse(ctx.isResolved(),
                    "El contexto recién creado no debe estar resuelto");
            assertNotNull(ctx.getPausedAt(),
                    "pausedAt debe quedar registrado");
        }

        @Test
        @DisplayName("isPaused() devuelve true justo después de pausar")
        void shouldReturnTrueAfterPause() {
            pauseService.pause(EXEC_ID, AUTO_NAME, REASON, buildPendingResult());

            assertTrue(pauseService.isPaused(EXEC_ID));
        }

        @Test
        @DisplayName("isPaused() devuelve false para una ejecución que nunca fue pausada")
        void shouldReturnFalseForUnknownExecution() {
            assertFalse(pauseService.isPaused("exec-never-paused"));
        }

        @Test
        @DisplayName("resolve() marca la pausa como resuelta y la retira del mapa")
        void shouldResolveAndRemovePause() {
            pauseService.pause(EXEC_ID, AUTO_NAME, REASON, buildPendingResult());

            Optional<SelfHealingPauseContext> resolved = pauseService.resolve(EXEC_ID);

            assertTrue(resolved.isPresent(), "resolve debe devolver el contexto que existía");
            assertTrue(resolved.get().isResolved(),
                    "El contexto devuelto debe tener resolved = true");
        }

        @Test
        @DisplayName("isPaused() devuelve false después de resolver")
        void shouldReturnFalseAfterResolve() {
            pauseService.pause(EXEC_ID, AUTO_NAME, REASON, buildPendingResult());
            pauseService.resolve(EXEC_ID);

            assertFalse(pauseService.isPaused(EXEC_ID),
                    "Tras resolver, la ejecución ya no debe estar pausada");
        }

        @Test
        @DisplayName("getPause() ya no encuentra el contexto después de resolver")
        void shouldNotFindPauseContextAfterResolve() {
            pauseService.pause(EXEC_ID, AUTO_NAME, REASON, buildPendingResult());
            pauseService.resolve(EXEC_ID);

            assertTrue(pauseService.getPause(EXEC_ID).isEmpty(),
                    "Después de resolver no debe existir el contexto en memoria");
        }

        @Test
        @DisplayName("resolve() sobre una ejecución no pausada devuelve Optional vacío sin lanzar excepción")
        void shouldReturnEmptyWhenResolvingNonPausedExecution() {
            Optional<SelfHealingPauseContext> result = pauseService.resolve("exec-not-paused");

            assertFalse(result.isPresent(),
                    "Resolver una ejecución no pausada debe devolver Optional.empty()");
        }

        @Test
        @DisplayName("getPause() devuelve el contexto con la pendingSelection intacta")
        void shouldPreservePendingSelectionInContext() {
            SelfHealingResultDTO pending = buildPendingResult();
            pauseService.pause(EXEC_ID, AUTO_NAME, REASON, pending);

            SelfHealingPauseContext ctx = pauseService.getPause(EXEC_ID).orElseThrow();

            assertSame(pending, ctx.getPendingSelection(),
                    "La pendingSelection debe ser la misma instancia que se pasó al pausar");
        }
    }

    // ─── Aislamiento entre ejecuciones ───────────────────────────────────────
    @Nested
    @DisplayName("Aislamiento: una pausa no afecta a otras ejecuciones")
    class PauseIsolation {

        @Test
        @DisplayName("Pausar exec-001 no pausa exec-002")
        void shouldNotPauseOtherExecution() {
            pauseService.pause(EXEC_ID, AUTO_NAME, REASON, buildPendingResult());

            assertFalse(pauseService.isPaused(EXEC_ID_2),
                    "exec-002 no debe estar pausada porque solo se pausó exec-001");
        }

        @Test
        @DisplayName("Resolver exec-001 no afecta el estado de las demás")
        void shouldNotAffectOtherExecutionsOnResolve() {
            pauseService.pause(EXEC_ID,   AUTO_NAME, REASON, buildPendingResult());
            pauseService.pause(EXEC_ID_2, AUTO_NAME, REASON, buildPendingResult());

            pauseService.resolve(EXEC_ID);

            assertFalse(pauseService.isPaused(EXEC_ID),   "exec-001 debe estar resuelta");
            assertTrue(pauseService.isPaused(EXEC_ID_2),  "exec-002 debe seguir pausada");
        }

        @Test
        @DisplayName("Dos ejecuciones pueden estar pausadas de forma simultánea")
        void shouldSupportMultipleConcurrentPauses() {
            pauseService.pause(EXEC_ID,   AUTO_NAME, "razón 1", buildPendingResult());
            pauseService.pause(EXEC_ID_2, AUTO_NAME, "razón 2", buildPendingResult());

            assertTrue(pauseService.isPaused(EXEC_ID));
            assertTrue(pauseService.isPaused(EXEC_ID_2));
        }
    }

    // ─── Staging: no persistencia de cambios ─────────────────────────────────
    @Nested
    @DisplayName("No persistencia de cambios cuando la ejecución está pausada")
    class StagingNoPersistence {

        @Test
        @DisplayName("clear() elimina todos los locators staged para la ejecución")
        void shouldRemoveAllStagedLocatorsOnClear() {
            stagingService.stage(buildStagedLocator(EXEC_ID));
            stagingService.stage(buildStagedLocator(EXEC_ID));

            assertTrue(stagingService.hasStaged(EXEC_ID),
                    "Debe haber locators staged antes de clear()");

            stagingService.clear(EXEC_ID);

            assertFalse(stagingService.hasStaged(EXEC_ID),
                    "Después de clear() no debe quedar ningún locator staged");
            assertTrue(stagingService.getStaged(EXEC_ID).isEmpty());
        }

        @Test
        @DisplayName("clear() de ejecución sin staging no lanza excepción")
        void shouldNotThrowWhenClearingEmptyOrUnknownExecution() {
            assertDoesNotThrow(() -> stagingService.clear("exec-without-staging"),
                    "Limpiar una ejecución sin staging no debe lanzar excepción");
        }

        @Test
        @DisplayName("Invariante pausa+staging: al detectar pausa el staging se limpia y no quedan cambios")
        void shouldLeaveNoChangesWhenPausedAndStagingCleared() {
            // Simula el flujo de EngineExecutor cuando detecta que la ejecución está pausada:
            // 1. Se acumularon locators durante la sesión (p.ej. del step anterior)
            stagingService.stage(buildStagedLocator(EXEC_ID));
            stagingService.stage(buildStagedLocator(EXEC_ID));

            // 2. El engine pausa la ejecución (sin selección de alternativa)
            pauseService.pause(EXEC_ID, AUTO_NAME, REASON, buildPendingResult());

            // 3. EngineExecutor detecta la pausa → llama a clear() en lugar de applyStagedLocators()
            if (pauseService.isPaused(EXEC_ID)) {
                stagingService.clear(EXEC_ID);
            }

            // Resultado: staging vacío, ningún cambio aplicado
            assertTrue(stagingService.getStaged(EXEC_ID).isEmpty(),
                    "No debe quedar ningún locator staged (ningún cambio aplicado)");
            // La pausa sigue activa (pendiente de resolución por el usuario)
            assertTrue(pauseService.isPaused(EXEC_ID),
                    "La ejecución debe seguir pausada esperando selección");
        }

        @Test
        @DisplayName("clear() no afecta los locators staged de otras ejecuciones")
        void shouldNotClearOtherExecutionStaging() {
            stagingService.stage(buildStagedLocator(EXEC_ID));
            stagingService.stage(buildStagedLocator(EXEC_ID_2));

            stagingService.clear(EXEC_ID);

            assertFalse(stagingService.hasStaged(EXEC_ID),
                    "exec-001 debe estar limpia");
            assertTrue(stagingService.hasStaged(EXEC_ID_2),
                    "Los staged de exec-002 no deben verse afectados");
        }

        @Test
        @DisplayName("Múltiples locators staged se acumulan correctamente antes del clear")
        void shouldAccumulateMultipleStagedLocators() {
            StagedHealedLocator loc1 = StagedHealedLocator.builder()
                    .executionId(EXEC_ID).testAutomationName(AUTO_NAME)
                    .originalLocator("By.id: btn-1").healedLocatorType("id").healedLocatorValue("btn-v2")
                    .scoreConfianza(85).source("AI").strategy("HEALENIUM")
                    .stagedAt(LocalDateTime.now()).build();

            StagedHealedLocator loc2 = StagedHealedLocator.builder()
                    .executionId(EXEC_ID).testAutomationName(AUTO_NAME)
                    .originalLocator("By.css: #form-submit").healedLocatorType("css").healedLocatorValue("#submit-v2")
                    .scoreConfianza(78).source("AI").strategy("HEALENIUM")
                    .stagedAt(LocalDateTime.now()).build();

            stagingService.stage(loc1);
            stagingService.stage(loc2);

            assertEquals(2, stagingService.getStaged(EXEC_ID).size(),
                    "Deben acumularse exactamente 2 locators staged");

            stagingService.clear(EXEC_ID);

            assertTrue(stagingService.getStaged(EXEC_ID).isEmpty(),
                    "clear() debe eliminar todos los locators acumulados");
        }

        @Test
        @DisplayName("Locator staged con executionId nulo o vacío es ignorado silenciosamente")
        void shouldIgnoreStagedLocatorWithBlankExecutionId() {
            StagedHealedLocator invalidNull = StagedHealedLocator.builder()
                    .executionId(null).healedLocatorType("id").healedLocatorValue("btn").build();
            StagedHealedLocator invalidBlank = StagedHealedLocator.builder()
                    .executionId("  ").healedLocatorType("id").healedLocatorValue("btn").build();

            assertDoesNotThrow(() -> stagingService.stage(invalidNull));
            assertDoesNotThrow(() -> stagingService.stage(invalidBlank));

            // No debe quedar nada staged para ninguna clave
            assertTrue(stagingService.getStaged(null).isEmpty());
            assertTrue(stagingService.getStaged("  ").isEmpty());
        }

        @Test
        @DisplayName("Locator staged nulo es ignorado silenciosamente")
        void shouldIgnoreNullStagedLocator() {
            assertDoesNotThrow(() -> stagingService.stage(null));
            assertTrue(stagingService.getStaged(EXEC_ID).isEmpty());
        }
    }

    // ─── Inmutabilidad de la snapshot devuelta por getStaged ─────────────────
    @Nested
    @DisplayName("getStaged() devuelve snapshot inmutable")
    class StagingSnapshot {

        @Test
        @DisplayName("La lista devuelta por getStaged() no puede modificarse")
        void shouldReturnUnmodifiableList() {
            stagingService.stage(buildStagedLocator(EXEC_ID));
            var snapshot = stagingService.getStaged(EXEC_ID);

            assertThrows(UnsupportedOperationException.class,
                    () -> snapshot.add(buildStagedLocator(EXEC_ID)),
                    "La lista devuelta debe ser inmutable");
        }

        @Test
        @DisplayName("Modificar la snapshot no altera el estado interno del servicio")
        void shouldNotAffectInternalStateWhenSnapshotModificationFails() {
            stagingService.stage(buildStagedLocator(EXEC_ID));

            try {
                stagingService.getStaged(EXEC_ID).clear();
            } catch (UnsupportedOperationException ignored) {
                // Esperado
            }

            // El estado interno debe seguir intacto
            assertEquals(1, stagingService.getStaged(EXEC_ID).size(),
                    "El estado interno no debe verse afectado por el intento de modificar la snapshot");
        }
    }

    // ─── Flujo completo: pausa → usuario resuelve → staging disponible ────────
    @Nested
    @DisplayName("Flujo completo: pausa, resolución y reanudación")
    class FullPauseFlow {

        @Test
        @DisplayName("Después de resolve(), la ejecución puede recibir nuevos staged locators")
        void shouldAcceptNewStagedLocatorsAfterResolve() {
            // El engine pausa la ejecución
            pauseService.pause(EXEC_ID, AUTO_NAME, REASON, buildPendingResult());
            stagingService.clear(EXEC_ID); // ningún cambio aplicado durante la pausa

            // El usuario selecciona y el engine reanuda
            pauseService.resolve(EXEC_ID);
            assertFalse(pauseService.isPaused(EXEC_ID));

            // Nueva ejecución puede hacer staging normalmente
            stagingService.stage(buildStagedLocator(EXEC_ID));
            assertEquals(1, stagingService.getStaged(EXEC_ID).size(),
                    "Después de resolver la pausa se pueden acumular locators para futuras corridas");
        }

        @Test
        @DisplayName("Pausar la misma ejecución dos veces reemplaza el contexto anterior")
        void shouldReplaceContextOnDoublePause() {
            SelfHealingResultDTO first  = buildPendingResult();
            SelfHealingResultDTO second = buildPendingResult();

            pauseService.pause(EXEC_ID, AUTO_NAME, "razón 1", first);
            pauseService.pause(EXEC_ID, AUTO_NAME, "razón 2", second);

            SelfHealingPauseContext ctx = pauseService.getPause(EXEC_ID).orElseThrow();
            assertEquals("razón 2", ctx.getReason(),
                    "El segundo pause() debe sobrescribir el contexto anterior");
            assertSame(second, ctx.getPendingSelection());
        }
    }
}
