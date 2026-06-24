package com.kraken.core.engine.selfhealing;

import com.kraken.dto.responses.v1.HealedLocatorDTO;
import com.kraken.dto.responses.v1.SelfHealingResultDTO;
import com.kraken.enums.SelfHealingConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TST-U-01 — Filtro score >= 60 y ordenamiento descendente
 *
 * Cubre:
 *  - Filtrado de candidatos bajo umbral MIN_CONFIDENCE_SCORE (60)
 *  - Límite exacto (60 pasa, 59 es rechazado)
 *  - Normalización de score en escala 0-1 antes del filtro
 *  - Ordenamiento descendente de alternativas por score
 *  - Primer resultado = locatorSeleccionado
 *  - source = AI cuando hay selección, null cuando no hay alternativas
 *  - nivelConfianza: alto (>=85), medio (>=70), bajo (<70)
 *  - requiereValidacion: false solo cuando score >= 85
 *  - Candidatos nulos, lista nula/vacía
 *  - Filtro de scope guard (tipo no permitido excluye la alternativa)
 *  - fromRawPayload delega correctamente a fromCandidates
 */
@DisplayName("TST-U-01 — HealeniumResponseAdapter: filtro score y ordenamiento")
class HealeniumResponseAdapterTest {

    private HealeniumResponseAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new HealeniumResponseAdapter();
    }

    // ─── helpers ────────────────────────────────────────────────────────────
    private HealeniumCandidate candidate(String tipo, String valor, double rawScore) {
        return HealeniumCandidate.builder().tipo(tipo).valor(valor).pathSimilarityScore(rawScore).build();
    }

    // ─── Filtro de umbral ────────────────────────────────────────────────────
    @Nested
    @DisplayName("Filtro de umbral de score")
    class ScoreThresholdFilter {

        @Test
        @DisplayName("Candidatos con score < 60 son excluidos")
        void shouldFilterOutCandidatesBelowThreshold() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id",    "btn-save", 0.59), // 59 — excluido
                    candidate("xpath", "//button",  0.50)  // 50 — excluido
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old-btn", candidates, "HEALENIUM");

            assertTrue(result.getAlternativas().isEmpty(),
                    "No debe haber alternativas cuando todos los scores son < 60");
            assertNull(result.getLocatorSeleccionado(),
                    "locatorSeleccionado debe ser null cuando no hay alternativas válidas");
        }

        @Test
        @DisplayName("Candidatos con score = 60 son incluidos (límite inferior)")
        void shouldIncludeCandidateWithExactlyThresholdScore() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "btn-save", 0.60) // exactamente 60 — debe pasar
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old-btn", candidates, "HEALENIUM");

            assertEquals(1, result.getAlternativas().size(),
                    "Candidato con score exactamente 60 debe ser incluido");
            assertEquals(60, result.getAlternativas().get(0).getScoreConfianza());
        }

        @Test
        @DisplayName("Candidatos con score = 59 son excluidos (límite inferior - 1)")
        void shouldExcludeCandidateJustBelowThreshold() {
            // 59/100 = 0.59 escala 0-1
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "btn-save", 59.0) // ya en escala 0-100
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old-btn", candidates, "HEALENIUM");

            assertTrue(result.getAlternativas().isEmpty(),
                    "Candidato con score 59 debe ser excluido");
        }

        @Test
        @DisplayName("Solo candidatos validos son incluidos cuando la lista es mixta")
        void shouldKeepOnlyValidCandidatesInMixedList() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id",    "btn-a", 0.90), // 90 — incluido
                    candidate("css",   "#btn-b", 0.55), // 55 — excluido
                    candidate("xpath", "//div",  0.75)  // 75 — incluido
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertEquals(2, result.getAlternativas().size(),
                    "Solo los candidatos con score >= 60 deben estar en la lista");
        }

        @Test
        @DisplayName("Score en escala 0-1 se normaliza a 0-100 antes del filtro")
        void shouldNormalizeScoreFrom0To1ScaleBeforeFiltering() {
            // 0.600 → round(60.0) = 60 → pasa
            // 0.594 → round(59.4) = 59 → falla (0.599 → round(59.9) = 60 también pasa por redondeo)
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id",  "btn-pass", 0.600),
                    candidate("css", "#btn-fail", 0.594)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertEquals(1, result.getAlternativas().size(),
                    "Solo el candidato con rawScore=0.600 (normalizado=60) debe pasar");
            assertEquals(60, result.getAlternativas().get(0).getScoreConfianza());
        }

        @Test
        @DisplayName("Score nulo se trata como 0 y es excluido")
        void shouldTreatNullScoreAsZeroAndExclude() {
            List<HealeniumCandidate> candidates = List.of(
                    HealeniumCandidate.builder().tipo("id").valor("btn").pathSimilarityScore(null).build()
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertTrue(result.getAlternativas().isEmpty(),
                    "Candidato con score null debe ser excluido (se trata como 0)");
        }
    }

    // ─── Ordenamiento descendente ────────────────────────────────────────────
    @Nested
    @DisplayName("Ordenamiento descendente por score")
    class DescendingScoreOrder {

        @Test
        @DisplayName("Las alternativas se ordenan de mayor a menor score")
        void shouldSortAlternativesDescendingByScore() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id",    "btn-70",  0.70),
                    candidate("css",   "#btn-90", 0.90),
                    candidate("xpath", "//btn-80", 0.80)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            List<HealedLocatorDTO> alts = result.getAlternativas();
            assertEquals(3, alts.size());
            assertEquals(90, alts.get(0).getScoreConfianza(), "Primero debe estar score 90");
            assertEquals(80, alts.get(1).getScoreConfianza(), "Segundo debe estar score 80");
            assertEquals(70, alts.get(2).getScoreConfianza(), "Tercero debe estar score 70");
        }

        @Test
        @DisplayName("Con un solo candidato válido el orden no altera el resultado")
        void shouldHandleSingleValidCandidateCorrectly() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "btn-75", 0.75)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertEquals(1, result.getAlternativas().size());
            assertEquals(75, result.getAlternativas().get(0).getScoreConfianza());
        }

        @Test
        @DisplayName("El locatorSeleccionado es siempre la alternativa con mayor score")
        void shouldSelectTopScoringAlternativeAsLocatorSeleccionado() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("xpath", "//btn-low",  0.62),
                    candidate("id",    "btn-high",   0.95),
                    candidate("css",   "#btn-mid",   0.78)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertNotNull(result.getLocatorSeleccionado());
            assertEquals(95, result.getLocatorSeleccionado().getScoreConfianza(),
                    "El seleccionado debe tener el score más alto");
            assertEquals("btn-high", result.getLocatorSeleccionado().getValor());
        }
    }

    // ─── Source ──────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("Asignación de source")
    class SourceAssignment {

        @Test
        @DisplayName("source = AI cuando hay alternativas disponibles")
        void shouldSetSourceAiWhenAlternativesExist() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "btn", 0.80)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertEquals(SelfHealingConstants.SOURCE_AI, result.getSource());
        }

        @Test
        @DisplayName("source = null cuando no hay alternativas válidas")
        void shouldSetSourceNullWhenNoValidAlternatives() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "btn", 0.30) // score < 60
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertNull(result.getSource());
        }
    }

    // ─── nivelConfianza ───────────────────────────────────────────────────────
    @Nested
    @DisplayName("Nivel de confianza calculado")
    class ConfidenceLevel {

        @Test
        @DisplayName("nivelConfianza = 'alto' para score >= 85")
        void shouldReturnAltoForScoreGe85() {
            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old",
                    List.of(candidate("id", "btn", 0.85)), "HEALENIUM");
            assertEquals("alto", result.getNivelConfianza());
        }

        @Test
        @DisplayName("nivelConfianza = 'medio' para score en [70, 84]")
        void shouldReturnMedioForScoreInRange70To84() {
            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old",
                    List.of(candidate("id", "btn", 0.70)), "HEALENIUM");
            assertEquals("medio", result.getNivelConfianza());
        }

        @Test
        @DisplayName("nivelConfianza = 'bajo' para score en [60, 69]")
        void shouldReturnBajoForScoreInRange60To69() {
            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old",
                    List.of(candidate("id", "btn", 0.60)), "HEALENIUM");
            assertEquals("bajo", result.getNivelConfianza());
        }

        @Test
        @DisplayName("nivelConfianza = 'bajo' cuando no hay alternativas")
        void shouldReturnBajoWhenNoAlternatives() {
            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", List.of(), "HEALENIUM");
            assertEquals("bajo", result.getNivelConfianza());
        }
    }

    // ─── requiereValidacion ──────────────────────────────────────────────────
    @Nested
    @DisplayName("Flag requiereValidacion")
    class RequiereValidacion {

        @Test
        @DisplayName("requiereValidacion = false solo cuando score >= 85")
        void shouldNotRequireValidationForHighScore() {
            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old",
                    List.of(candidate("id", "btn", 0.90)), "HEALENIUM");
            assertFalse(result.getRequiereValidacion());
        }

        @Test
        @DisplayName("requiereValidacion = true para score < 85")
        void shouldRequireValidationForLowScore() {
            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old",
                    List.of(candidate("id", "btn", 0.72)), "HEALENIUM");
            assertTrue(result.getRequiereValidacion());
        }

        @Test
        @DisplayName("requiereValidacion = true cuando no hay alternativas")
        void shouldRequireValidationWhenNoAlternatives() {
            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", List.of(), "HEALENIUM");
            assertTrue(result.getRequiereValidacion());
        }
    }

    // ─── Entradas vacías / nulas ──────────────────────────────────────────────
    @Nested
    @DisplayName("Manejo de entradas vacías o nulas")
    class EmptyAndNullInputs {

        @Test
        @DisplayName("Lista de candidatos nula devuelve resultado vacío (no NPE)")
        void shouldHandleNullCandidateList() {
            assertDoesNotThrow(() -> {
                SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", null, "HEALENIUM");
                assertTrue(result.getAlternativas().isEmpty());
                assertNull(result.getLocatorSeleccionado());
            });
        }

        @Test
        @DisplayName("Lista de candidatos vacía devuelve resultado vacío")
        void shouldHandleEmptyCandidateList() {
            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", List.of(), "HEALENIUM");

            assertTrue(result.getAlternativas().isEmpty());
            assertNull(result.getLocatorSeleccionado());
            assertNull(result.getSource());
        }

        @Test
        @DisplayName("Candidatos nulos dentro de la lista son ignorados sin NPE")
        void shouldIgnoreNullCandidatesInList() {
            List<HealeniumCandidate> candidates = new java.util.ArrayList<>();
            candidates.add(null);
            candidates.add(candidate("id", "btn", 0.80));

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertEquals(1, result.getAlternativas().size(),
                    "Solo el candidato no-nulo debe ser procesado");
        }

        @Test
        @DisplayName("locatorOriginal se preserva en la respuesta")
        void shouldPreserveLocatorOriginalInResult() {
            String original = "By.id: btn-original-123";
            SelfHealingResultDTO result = adapter.fromCandidates(original, List.of(), "HEALENIUM");
            assertEquals(original, result.getLocatorOriginal());
        }

        @Test
        @DisplayName("Estrategia se preserva en la respuesta")
        void shouldPreserveEstrategiaInResult() {
            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old",
                    List.of(candidate("id", "btn", 0.75)), "HEURISTIC_DOM");
            assertEquals("HEURISTIC_DOM", result.getEstrategia());
        }
    }

    // ─── Filtro ScopeGuard ────────────────────────────────────────────────────
    @Nested
    @DisplayName("Filtro de ScopeGuard (tipos de locator permitidos)")
    class ScopeGuardFilter {

        @Test
        @DisplayName("Candidato con tipo no permitido se excluye aunque su score sea alto")
        void shouldExcludeCandidateWithDisallowedLocatorType() {
            // Tipo "class" no está en la lista permitida de SelfHealingScopeGuard
            List<HealeniumCandidate> candidates = List.of(
                    candidate("class", "my-button", 0.95)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertTrue(result.getAlternativas().isEmpty(),
                    "Candidatos con tipo no permitido deben ser excluidos independientemente del score");
        }

        @Test
        @DisplayName("Candidato con tipo permitido y score valido pasa el filtro")
        void shouldAcceptCandidateWithAllowedType() {
            for (String tipo : List.of("id", "name", "css", "xpath")) {
                List<HealeniumCandidate> candidates = List.of(
                        candidate(tipo, "some-value", 0.80)
                );
                SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");
                assertFalse(result.getAlternativas().isEmpty(),
                        "Tipo '" + tipo + "' debería ser permitido por ScopeGuard");
            }
        }

        @Test
        @DisplayName("Candidato con valor vacío se excluye por ScopeGuard")
        void shouldExcludeCandidateWithBlankValue() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "   ", 0.90)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertTrue(result.getAlternativas().isEmpty(),
                    "Candidato con valor en blanco debe ser excluido");
        }
    }

    // ─── fromRawPayload ───────────────────────────────────────────────────────
    @Nested
    @DisplayName("fromRawPayload — delega a fromCandidates con normalización")
    class FromRawPayload {

        @Test
        @DisplayName("Candidatos en formato Map con scores válidos son filtrados y ordenados")
        void shouldFilterAndSortCandidatesFromRawPayload() {
            List<Map<String, Object>> rawCandidates = List.of(
                    Map.of("tipo", "id",    "valor", "btn-90",  "score", 0.90),
                    Map.of("tipo", "css",   "valor", "#btn-55", "score", 0.55), // excluido
                    Map.of("tipo", "xpath", "valor", "//btn-75","score", 0.75)
            );

            SelfHealingResultDTO result = adapter.fromRawPayload("By.id: old", rawCandidates, "HEALENIUM");

            assertEquals(2, result.getAlternativas().size(),
                    "Solo candidatos con score >= 60 deben aparecer");
            // Orden descendente
            assertEquals(90, result.getAlternativas().get(0).getScoreConfianza());
            assertEquals(75, result.getAlternativas().get(1).getScoreConfianza());
        }

        @Test
        @DisplayName("Acepta claves alternativas para tipo, valor y score en el mapa")
        void shouldAcceptAlternativeKeysInRawPayload() {
            List<Map<String, Object>> rawCandidates = List.of(
                    Map.of("locatorType", "id", "locatorValue", "btn-alt", "pathSimilarity", 0.80)
            );

            SelfHealingResultDTO result = adapter.fromRawPayload("By.id: old", rawCandidates, "HEALENIUM");

            assertEquals(1, result.getAlternativas().size(),
                    "Debe reconocer claves alternativas 'locatorType', 'locatorValue', 'pathSimilarity'");
        }

        @Test
        @DisplayName("Lista nula de rawCandidates no lanza excepción")
        void shouldHandleNullRawPayload() {
            assertDoesNotThrow(() -> {
                SelfHealingResultDTO result = adapter.fromRawPayload("By.id: old", null, "HEALENIUM");
                assertTrue(result.getAlternativas().isEmpty());
            });
        }
    }

    // ─── Constante MIN_CONFIDENCE_SCORE ──────────────────────────────────────
    @Test
    @DisplayName("SelfHealingConstants.MIN_CONFIDENCE_SCORE debe ser 60")
    void shouldHaveExpectedMinConfidenceScoreConstant() {
        assertEquals(60, SelfHealingConstants.MIN_CONFIDENCE_SCORE,
                "El umbral mínimo de confianza debe mantenerse en 60");
    }
}
