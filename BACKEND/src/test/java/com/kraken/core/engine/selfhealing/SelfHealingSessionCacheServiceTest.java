package com.kraken.core.engine.selfhealing;

import org.junit.jupiter.api.*;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TST-U-05 — SessionHealingCache: omite pasos ya sanados en la misma sesión
 *
 * Cubre BE-07:
 *   - markHealed() registra el paso como sanado dentro la sesión
 *   - isAlreadyHealed() devuelve true exactamente para los pasos previamente registrados
 *   - clearSession() elimina toda la caché de la ejecución al finalizar
 *   - Normalización case-insensitive y trim para la clave de paso
 *   - Inputs nulos/vacíos se ignoran silenciosamente (no lanzan, no registran)
 *   - Aislamiento: la caché de una ejecución no afecta a otra
 *   - getHealedSteps() devuelve snapshot inmutable con los pasos registrados
 *
 * Traza: BDD-10; RN-17, RN-18
 */
@DisplayName("TST-U-05 — SessionHealingCache (omite pasos healed en misma sesión)")
class SelfHealingSessionCacheServiceTest {

    private SelfHealingSessionCacheService cacheService;

    private static final String EXEC_ID   = "exec-session-01";
    private static final String EXEC_ID_2 = "exec-session-02";
    private static final String STEP_KEY  = "click #login-btn";

    @BeforeEach
    void setUp() {
        cacheService = new SelfHealingSessionCacheService();
    }

    // ─── 1. Flujo principal: marcar → consultar ───────────────────────────────

    @Nested
    @DisplayName("Ciclo markHealed → isAlreadyHealed")
    class MarkAndCheck {

        @Test
        @DisplayName("Un paso no registrado devuelve false")
        void shouldReturnFalseForUnregisteredStep() {
            assertFalse(cacheService.isAlreadyHealed(EXEC_ID, STEP_KEY),
                    "Un paso que nunca se marcó no debe estar en caché");
        }

        @Test
        @DisplayName("markHealed() hace que isAlreadyHealed() devuelva true para ese paso")
        void shouldReturnTrueAfterMarkHealed() {
            cacheService.markHealed(EXEC_ID, STEP_KEY);

            assertTrue(cacheService.isAlreadyHealed(EXEC_ID, STEP_KEY),
                    "El paso debe considerarse ya sanado después de markHealed()");
        }

        @Test
        @DisplayName("Un paso marcado en exec-001 no aparece como sanado en exec-002")
        void shouldNotLeakAcrossExecutions() {
            cacheService.markHealed(EXEC_ID, STEP_KEY);

            assertFalse(cacheService.isAlreadyHealed(EXEC_ID_2, STEP_KEY),
                    "El paso healed de exec-001 no debe verse en exec-002");
        }

        @Test
        @DisplayName("Múltiples pasos independientes se registran y consultan correctamente")
        void shouldTrackMultipleStepsIndependently() {
            String step1 = "click #submit-btn";
            String step2 = "fill #username";
            String step3 = "navigate to /dashboard";

            cacheService.markHealed(EXEC_ID, step1);
            cacheService.markHealed(EXEC_ID, step2);
            // step3 NO se marca

            assertAll(
                    () -> assertTrue(cacheService.isAlreadyHealed(EXEC_ID, step1),
                            "step1 debe estar marcado"),
                    () -> assertTrue(cacheService.isAlreadyHealed(EXEC_ID, step2),
                            "step2 debe estar marcado"),
                    () -> assertFalse(cacheService.isAlreadyHealed(EXEC_ID, step3),
                            "step3 jamás fue marcado")
            );
        }

        @Test
        @DisplayName("Registrar el mismo paso dos veces no genera duplicados")
        void shouldNotDuplicateWhenMarkingTwice() {
            cacheService.markHealed(EXEC_ID, STEP_KEY);
            cacheService.markHealed(EXEC_ID, STEP_KEY);

            Set<String> steps = cacheService.getHealedSteps(EXEC_ID);
            assertEquals(1, steps.size(),
                    "El mismo paso registrado dos veces debe aparecer una sola vez");
        }
    }

    // ─── 2. Normalización (RN-18) ────────────────────────────────────────────

    @Nested
    @DisplayName("Normalización de stepKey: case-insensitive y trim")
    class Normalization {

        @Test
        @DisplayName("isAlreadyHealed() es case-insensitive (mayúsculas = minúsculas)")
        void shouldBeCaseInsensitive() {
            cacheService.markHealed(EXEC_ID, "Click #Login-Btn");

            assertAll(
                    () -> assertTrue(cacheService.isAlreadyHealed(EXEC_ID, "click #login-btn"),
                            "Minúsculas deben coincidir"),
                    () -> assertTrue(cacheService.isAlreadyHealed(EXEC_ID, "CLICK #LOGIN-BTN"),
                            "Mayúsculas deben coincidir"),
                    () -> assertTrue(cacheService.isAlreadyHealed(EXEC_ID, "Click #Login-Btn"),
                            "Casing mixto original debe coincidir")
            );
        }

        @Test
        @DisplayName("isAlreadyHealed() ignora espacios al inicio y al final del stepKey")
        void shouldTrimStepKey() {
            cacheService.markHealed(EXEC_ID, "  " + STEP_KEY + "  ");

            assertAll(
                    () -> assertTrue(cacheService.isAlreadyHealed(EXEC_ID, STEP_KEY),
                            "Sin espacios extras debe coincidir"),
                    () -> assertTrue(cacheService.isAlreadyHealed(EXEC_ID, "  " + STEP_KEY),
                            "Espacios al inicio deben ignorarse"),
                    () -> assertTrue(cacheService.isAlreadyHealed(EXEC_ID, STEP_KEY + "  "),
                            "Espacios al final deben ignorarse")
            );
        }

        @Test
        @DisplayName("Combina case-insensitive + trim: variantes distintas del mismo paso son equivalentes")
        void shouldNormalizeCombined() {
            cacheService.markHealed(EXEC_ID, "  Fill #Username  ");

            assertTrue(cacheService.isAlreadyHealed(EXEC_ID, "fill #username"),
                    "Versión trimmed + lowercase debe coincidir");
        }

        @Test
        @DisplayName("getHealedSteps() almacena la forma normalizada, no la original")
        void shouldStoreNormalizedForm() {
            cacheService.markHealed(EXEC_ID, "  Navigate To /Dashboard  ");

            Set<String> steps = cacheService.getHealedSteps(EXEC_ID);
            assertEquals(1, steps.size());
            assertTrue(steps.contains("navigate to /dashboard"),
                    "La clave almacenada debe estar normalizada (trimmed + lowercase)");
        }
    }

    // ─── 3. clearSession (RN-17) ─────────────────────────────────────────────

    @Nested
    @DisplayName("clearSession() — limpieza al finalizar la sesión")
    class ClearSession {

        @Test
        @DisplayName("clearSession() elimina todos los pasos registrados para la ejecución")
        void shouldRemoveAllHealedStepsOnClear() {
            cacheService.markHealed(EXEC_ID, "step-a");
            cacheService.markHealed(EXEC_ID, "step-b");

            assertTrue(cacheService.isAlreadyHealed(EXEC_ID, "step-a"),
                    "Precondición: step-a debe estar en caché");

            cacheService.clearSession(EXEC_ID);

            assertAll(
                    () -> assertFalse(cacheService.isAlreadyHealed(EXEC_ID, "step-a"),
                            "Después de clear, step-a no debe estar en caché"),
                    () -> assertFalse(cacheService.isAlreadyHealed(EXEC_ID, "step-b"),
                            "Después de clear, step-b no debe estar en caché"),
                    () -> assertTrue(cacheService.getHealedSteps(EXEC_ID).isEmpty(),
                            "getHealedSteps debe estar vacía tras clearSession()")
            );
        }

        @Test
        @DisplayName("clearSession() de una ejecución no limpia las demás")
        void shouldNotClearOtherExecutionSessions() {
            cacheService.markHealed(EXEC_ID,   "step-x");
            cacheService.markHealed(EXEC_ID_2, "step-y");

            cacheService.clearSession(EXEC_ID);

            assertFalse(cacheService.isAlreadyHealed(EXEC_ID, "step-x"),
                    "exec-001 debe estar limpia");
            assertTrue(cacheService.isAlreadyHealed(EXEC_ID_2, "step-y"),
                    "exec-002 debe conservar su caché");
        }

        @Test
        @DisplayName("clearSession() de una ejecución sin caché no lanza excepción")
        void shouldNotThrowWhenClearingUnknownExecution() {
            assertDoesNotThrow(() -> cacheService.clearSession("exec-never-existed"),
                    "Limpiar una sesión inexistente no debe lanzar excepción");
        }

        @Test
        @DisplayName("Se puede reutilizar el mismo executionId después de clearSession()")
        void shouldAllowReuseOfExecutionIdAfterClear() {
            cacheService.markHealed(EXEC_ID, STEP_KEY);
            cacheService.clearSession(EXEC_ID);

            // Simula una nueva corrida con el mismo ID
            assertFalse(cacheService.isAlreadyHealed(EXEC_ID, STEP_KEY),
                    "El paso no debe aparecer como healed en la nueva corrida");

            // Se puede volver a marcar
            cacheService.markHealed(EXEC_ID, STEP_KEY);
            assertTrue(cacheService.isAlreadyHealed(EXEC_ID, STEP_KEY));
        }
    }

    // ─── 4. Inputs inválidos (defensivos) ────────────────────────────────────

    @Nested
    @DisplayName("Inputs inválidos: null y blank se ignoran silenciosamente")
    class InvalidInputs {

        @Test
        @DisplayName("markHealed() con executionId nulo no registra nada")
        void shouldIgnoreNullExecutionIdOnMark() {
            assertDoesNotThrow(() -> cacheService.markHealed(null, STEP_KEY));
            assertTrue(cacheService.getHealedSteps(null).isEmpty());
        }

        @Test
        @DisplayName("markHealed() con executionId vacío no registra nada")
        void shouldIgnoreBlankExecutionIdOnMark() {
            assertDoesNotThrow(() -> cacheService.markHealed("  ", STEP_KEY));
        }

        @Test
        @DisplayName("markHealed() con stepKey nulo no registra nada")
        void shouldIgnoreNullStepKeyOnMark() {
            assertDoesNotThrow(() -> cacheService.markHealed(EXEC_ID, null));
            assertTrue(cacheService.getHealedSteps(EXEC_ID).isEmpty());
        }

        @Test
        @DisplayName("markHealed() con stepKey vacío no registra nada")
        void shouldIgnoreBlankStepKeyOnMark() {
            assertDoesNotThrow(() -> cacheService.markHealed(EXEC_ID, "   "));
            assertTrue(cacheService.getHealedSteps(EXEC_ID).isEmpty());
        }

        @Test
        @DisplayName("isAlreadyHealed() con executionId nulo devuelve false sin excepción")
        void shouldReturnFalseForNullExecutionIdOnCheck() {
            assertFalse(cacheService.isAlreadyHealed(null, STEP_KEY));
        }

        @Test
        @DisplayName("isAlreadyHealed() con stepKey nulo devuelve false sin excepción")
        void shouldReturnFalseForNullStepKeyOnCheck() {
            cacheService.markHealed(EXEC_ID, STEP_KEY);
            assertFalse(cacheService.isAlreadyHealed(EXEC_ID, null));
        }

        @Test
        @DisplayName("isAlreadyHealed() con ambos parámetros nulos devuelve false")
        void shouldReturnFalseForBothNullParameters() {
            assertFalse(cacheService.isAlreadyHealed(null, null));
        }

        @Test
        @DisplayName("getHealedSteps() con executionId nulo devuelve colección vacía")
        void shouldReturnEmptyForNullExecutionIdOnGet() {
            assertTrue(cacheService.getHealedSteps(null).isEmpty());
        }

        @Test
        @DisplayName("clearSession() con executionId nulo no lanza excepción")
        void shouldNotThrowWhenClearingWithNullExecutionId() {
            assertDoesNotThrow(() -> cacheService.clearSession(null));
        }
    }

    // ─── 5. Snapshot inmutable de getHealedSteps() ───────────────────────────

    @Nested
    @DisplayName("getHealedSteps() devuelve snapshot inmutable")
    class GetHealedStepsSnapshot {

        @Test
        @DisplayName("getHealedSteps() devuelve todos los pasos registrados en la sesión")
        void shouldReturnAllRegisteredSteps() {
            cacheService.markHealed(EXEC_ID, "step-1");
            cacheService.markHealed(EXEC_ID, "step-2");
            cacheService.markHealed(EXEC_ID, "step-3");

            Set<String> steps = cacheService.getHealedSteps(EXEC_ID);
            assertEquals(3, steps.size());
            assertTrue(steps.containsAll(Set.of("step-1", "step-2", "step-3")));
        }

        @Test
        @DisplayName("La colección devuelta por getHealedSteps() no puede modificarse")
        void shouldReturnUnmodifiableSet() {
            cacheService.markHealed(EXEC_ID, STEP_KEY);
            Set<String> snapshot = cacheService.getHealedSteps(EXEC_ID);

            assertThrows(UnsupportedOperationException.class,
                    () -> snapshot.add("intruder"),
                    "El Set devuelto debe ser inmutable");
        }

        @Test
        @DisplayName("Modificar la snapshot no altera el estado interno del servicio")
        void shouldNotAffectInternalStateFromExternalModification() {
            cacheService.markHealed(EXEC_ID, STEP_KEY);
            Set<String> snapshot = cacheService.getHealedSteps(EXEC_ID);

            try {
                snapshot.clear();
            } catch (UnsupportedOperationException ignored) {
                // Esperado
            }

            // El estado interno debe seguir intacto
            assertTrue(cacheService.isAlreadyHealed(EXEC_ID, STEP_KEY),
                    "El estado interno no debe verse afectado por intentos de modificar la snapshot");
        }

        @Test
        @DisplayName("getHealedSteps() de ejecución sin pasos devuelve un set vacío")
        void shouldReturnEmptySetForExecutionWithNoSteps() {
            Set<String> steps = cacheService.getHealedSteps("exec-no-steps");
            assertTrue(steps.isEmpty());
        }
    }

    // ─── 6. Aislamiento entre ejecuciones paralelas ──────────────────────────

    @Nested
    @DisplayName("Aislamiento entre ejecuciones paralelas (RN-17)")
    class ParallelExecutionIsolation {

        @Test
        @DisplayName("Dos ejecuciones acumulan sus propias cachés independientes")
        void shouldMaintainSeparateCachesPerExecution() {
            cacheService.markHealed(EXEC_ID,   "step-A");
            cacheService.markHealed(EXEC_ID_2, "step-B");

            assertAll(
                    () -> assertTrue(cacheService.isAlreadyHealed(EXEC_ID,   "step-A")),
                    () -> assertFalse(cacheService.isAlreadyHealed(EXEC_ID,  "step-B"),
                            "step-B es de exec-002, no debe verse en exec-001"),
                    () -> assertFalse(cacheService.isAlreadyHealed(EXEC_ID_2,"step-A"),
                            "step-A es de exec-001, no debe verse en exec-002"),
                    () -> assertTrue(cacheService.isAlreadyHealed(EXEC_ID_2, "step-B"))
            );
        }

        @Test
        @DisplayName("Múltiples ejecuciones pueden tener la misma stepKey sin colisión")
        void shouldAllowSameStepKeyInDifferentExecutions() {
            cacheService.markHealed(EXEC_ID,   STEP_KEY);
            cacheService.markHealed(EXEC_ID_2, STEP_KEY);

            assertTrue(cacheService.isAlreadyHealed(EXEC_ID,   STEP_KEY));
            assertTrue(cacheService.isAlreadyHealed(EXEC_ID_2, STEP_KEY));

            cacheService.clearSession(EXEC_ID);

            assertFalse(cacheService.isAlreadyHealed(EXEC_ID,   STEP_KEY),
                    "exec-001 limpiada → no debe tener el step");
            assertTrue(cacheService.isAlreadyHealed(EXEC_ID_2, STEP_KEY),
                    "exec-002 sigue activa → debe conservar el step");
        }
    }
}
