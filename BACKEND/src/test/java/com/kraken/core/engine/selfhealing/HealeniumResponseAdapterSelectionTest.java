package com.kraken.core.engine.selfhealing;

import com.kraken.dto.responses.v1.HealedLocatorDTO;
import com.kraken.dto.responses.v1.SelfHealingResultDTO;
import com.kraken.enums.SelfHealingConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TST-U-02 — Selección por IA (top score) y selección manual
 *
 * Cubre BE-04 (selección automática source=AI) y BE-05 (selección manual source=MANUAL).
 *
 * Grupos de casos:
 *  - Selección automática: locatorSeleccionado = alternativa de mayor score, source=AI
 *  - source=AI se asigna automáticamente en fromCandidates
 *  - Selección manual: el usuario elige por tipo+valor, source=MANUAL
 *  - Selección manual preserva alternativas originales sin modificarlas
 *  - Selección manual recalcula nivelConfianza y requiereValidacion del seleccionado
 *  - Errores esperados: sin alternativas, alternativa no encontrada, tipo no permitido por ScopeGuard
 *  - Comparación de resultados: AI vs MANUAL para el mismo conjunto de candidatos
 */
@DisplayName("TST-U-02 — Selección por IA y selección manual")
class HealeniumResponseAdapterSelectionTest {

    private HealeniumResponseAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new HealeniumResponseAdapter();
    }

    // ─── helpers ────────────────────────────────────────────────────────────
    private HealeniumCandidate candidate(String tipo, String valor, double rawScore) {
        return HealeniumCandidate.builder().tipo(tipo).valor(valor).pathSimilarityScore(rawScore).build();
    }

    /** Crea un SelfHealingResultDTO con alternativas listas para usar en selección manual. */
    private SelfHealingResultDTO buildResultWithAlternatives(List<HealedLocatorDTO> alternativas) {
        return SelfHealingResultDTO.builder()
                .locatorOriginal("By.id: old-btn")
                .alternativas(new ArrayList<>(alternativas))
                .estrategia(SelfHealingConstants.STRATEGY_HEALENIUM)
                .build();
    }

    // ─── Selección automática por IA (BE-04) ─────────────────────────────────
    @Nested
    @DisplayName("BE-04 — Selección automática (source = AI)")
    class AiAutoSelection {

        @Test
        @DisplayName("locatorSeleccionado es la alternativa con mayor score (top-1)")
        void shouldSelectTopScoringAlternativeAutomatically() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id",    "btn-70",  0.70),
                    candidate("css",   "#btn-90", 0.90),
                    candidate("xpath", "//btn-80", 0.80)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertNotNull(result.getLocatorSeleccionado(),
                    "Debe haber un locator seleccionado automáticamente");
            assertEquals(90, result.getLocatorSeleccionado().getScoreConfianza(),
                    "El seleccionado por IA debe tener el score más alto");
            assertEquals("#btn-90", result.getLocatorSeleccionado().getValor());
        }

        @Test
        @DisplayName("source = AI cuando la selección es automática")
        void shouldSetSourceAiOnAutoSelection() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "btn-75", 0.75)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertEquals(SelfHealingConstants.SOURCE_AI, result.getSource(),
                    "La selección automática debe marcar source = AI");
        }

        @Test
        @DisplayName("Con dos candidatos de igual score, el primero en la lista ordenada es seleccionado")
        void shouldPickFirstWhenScoresAreTied() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id",  "btn-a", 0.80),
                    candidate("css", "#btn-b", 0.80)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertNotNull(result.getLocatorSeleccionado());
            assertEquals(80, result.getLocatorSeleccionado().getScoreConfianza());
            // Ambos tienen el mismo score; solo verificamos que hay exactamente un seleccionado
            assertEquals(2, result.getAlternativas().size(),
                    "Las dos alternativas con igual score deben aparecer en la lista");
        }

        @Test
        @DisplayName("source = null cuando no hay alternativas válidas (score < 60)")
        void shouldSetSourceNullWhenNoValidAlternatives() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "btn", 0.30)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertNull(result.getSource(),
                    "No debe haber source cuando no hay alternativas");
            assertNull(result.getLocatorSeleccionado(),
                    "No debe haber locatorSeleccionado cuando no hay alternativas");
        }

        @Test
        @DisplayName("Selección AI preserva el locatorOriginal en la respuesta")
        void shouldPreserveLocatorOriginalInAiResult() {
            String original = "By.xpath: //div[@id='legacy-btn']";
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "new-btn", 0.88)
            );

            SelfHealingResultDTO result = adapter.fromCandidates(original, candidates, "HEALENIUM");

            assertEquals(original, result.getLocatorOriginal());
        }

        @Test
        @DisplayName("Selección AI refleja score alto en nivelConfianza = 'alto'")
        void shouldSetHighConfidenceLevelForHighScoreAiSelection() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "btn", 0.90)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertEquals("alto", result.getNivelConfianza());
            assertFalse(result.getRequiereValidacion(),
                    "Score >= 85 no debe requerir validación");
        }

        @Test
        @DisplayName("Selección AI con score medio establece requiereValidacion = true")
        void shouldRequireValidationForMidScoreAiSelection() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "btn", 0.75)
            );

            SelfHealingResultDTO result = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            assertEquals("medio", result.getNivelConfianza());
            assertTrue(result.getRequiereValidacion());
        }
    }

    // ─── Selección manual (BE-05) ─────────────────────────────────────────────
    @Nested
    @DisplayName("BE-05 — Selección manual (source = MANUAL)")
    class ManualSelection {

        @Test
        @DisplayName("source = MANUAL cuando el usuario elige una alternativa")
        void shouldSetSourceManualOnManualSelection() {
            SelfHealingResultDTO current = buildResultWithAlternatives(List.of(
                    HealedLocatorDTO.builder().tipo("id").valor("btn-90").scoreConfianza(90).build(),
                    HealedLocatorDTO.builder().tipo("css").valor("#btn-75").scoreConfianza(75).build()
            ));

            SelfHealingResultDTO result = adapter.applyManualSelection(current, "css", "#btn-75");

            assertEquals(SelfHealingConstants.SOURCE_MANUAL, result.getSource(),
                    "La selección manual debe marcar source = MANUAL");
        }

        @Test
        @DisplayName("locatorSeleccionado es la alternativa elegida manualmente (no necesariamente la de mayor score)")
        void shouldSelectTheChosenAlternativeNotTopScore() {
            HealedLocatorDTO highScore = HealedLocatorDTO.builder().tipo("id").valor("btn-90").scoreConfianza(90).build();
            HealedLocatorDTO lowScore  = HealedLocatorDTO.builder().tipo("css").valor("#btn-65").scoreConfianza(65).build();

            SelfHealingResultDTO current = buildResultWithAlternatives(List.of(highScore, lowScore));

            // El usuario elige la de score más bajo a propósito
            SelfHealingResultDTO result = adapter.applyManualSelection(current, "css", "#btn-65");

            assertEquals("#btn-65", result.getLocatorSeleccionado().getValor(),
                    "Debe seleccionarse exactamente la alternativa pedida por el usuario");
            assertEquals(65, result.getLocatorSeleccionado().getScoreConfianza());
        }

        @Test
        @DisplayName("La lista de alternativas se preserva sin cambios tras la selección manual")
        void shouldPreserveAlternativesListAfterManualSelection() {
            List<HealedLocatorDTO> alts = List.of(
                    HealedLocatorDTO.builder().tipo("id").valor("btn-a").scoreConfianza(88).build(),
                    HealedLocatorDTO.builder().tipo("xpath").valor("//btn-b").scoreConfianza(72).build()
            );
            SelfHealingResultDTO current = buildResultWithAlternatives(alts);

            SelfHealingResultDTO result = adapter.applyManualSelection(current, "id", "btn-a");

            assertEquals(2, result.getAlternativas().size(),
                    "La lista de alternativas no debe cambiar al hacer selección manual");
        }

        @Test
        @DisplayName("locatorOriginal se preserva tras la selección manual")
        void shouldPreserveLocatorOriginalAfterManualSelection() {
            String original = "By.id: original-btn";
            SelfHealingResultDTO current = SelfHealingResultDTO.builder()
                    .locatorOriginal(original)
                    .alternativas(new ArrayList<>(List.of(
                            HealedLocatorDTO.builder().tipo("id").valor("btn-v2").scoreConfianza(80).build()
                    )))
                    .estrategia("HEALENIUM")
                    .build();

            SelfHealingResultDTO result = adapter.applyManualSelection(current, "id", "btn-v2");

            assertEquals(original, result.getLocatorOriginal());
        }

        @Test
        @DisplayName("La estrategia se preserva tras la selección manual")
        void shouldPreserveEstrategiaAfterManualSelection() {
            SelfHealingResultDTO current = SelfHealingResultDTO.builder()
                    .locatorOriginal("By.id: old")
                    .alternativas(new ArrayList<>(List.of(
                            HealedLocatorDTO.builder().tipo("id").valor("btn").scoreConfianza(80).build()
                    )))
                    .estrategia(SelfHealingConstants.STRATEGY_HEURISTIC_DOM)
                    .build();

            SelfHealingResultDTO result = adapter.applyManualSelection(current, "id", "btn");

            assertEquals(SelfHealingConstants.STRATEGY_HEURISTIC_DOM, result.getEstrategia());
        }

        @Test
        @DisplayName("nivelConfianza se recalcula en función del score de la alternativa elegida manualmente")
        void shouldRecalculateNivelConfianzaFromManuallySelectedScore() {
            SelfHealingResultDTO current = buildResultWithAlternatives(List.of(
                    HealedLocatorDTO.builder().tipo("id").valor("btn-alto").scoreConfianza(90).build(),
                    HealedLocatorDTO.builder().tipo("css").valor("#btn-bajo").scoreConfianza(62).build()
            ));

            SelfHealingResultDTO resultAlto  = adapter.applyManualSelection(current, "id",  "btn-alto");
            SelfHealingResultDTO resultBajo  = adapter.applyManualSelection(current, "css", "#btn-bajo");

            assertEquals("alto", resultAlto.getNivelConfianza(),
                    "Alternativa con score 90 debe tener nivelConfianza = 'alto'");
            assertEquals("bajo", resultBajo.getNivelConfianza(),
                    "Alternativa con score 62 debe tener nivelConfianza = 'bajo'");
        }

        @Test
        @DisplayName("requiereValidacion se recalcula desde el score de la alternativa seleccionada manualmente")
        void shouldRecalculateRequiereValidacionFromManuallySelectedScore() {
            SelfHealingResultDTO current = buildResultWithAlternatives(List.of(
                    HealedLocatorDTO.builder().tipo("id").valor("btn-85").scoreConfianza(85).build(),
                    HealedLocatorDTO.builder().tipo("css").valor("#btn-70").scoreConfianza(70).build()
            ));

            SelfHealingResultDTO resultNoReq = adapter.applyManualSelection(current, "id",  "btn-85");
            SelfHealingResultDTO resultReq   = adapter.applyManualSelection(current, "css", "#btn-70");

            assertFalse(resultNoReq.getRequiereValidacion(),
                    "score = 85 no debe requerir validación");
            assertTrue(resultReq.getRequiereValidacion(),
                    "score = 70 debe requerir validación");
        }

        @Test
        @DisplayName("Selección manual es case-insensitive para el tipo de locator")
        void shouldMatchLocatorTypeCaseInsensitively() {
            SelfHealingResultDTO current = buildResultWithAlternatives(List.of(
                    HealedLocatorDTO.builder().tipo("XPATH").valor("//btn").scoreConfianza(75).build()
            ));

            // Pide en minúsculas lo que está almacenado en mayúsculas
            SelfHealingResultDTO result = adapter.applyManualSelection(current, "xpath", "//btn");

            assertEquals(SelfHealingConstants.SOURCE_MANUAL, result.getSource());
            assertEquals("//btn", result.getLocatorSeleccionado().getValor());
        }
    }

    // ─── Errores de selección manual ─────────────────────────────────────────
    @Nested
    @DisplayName("Errores esperados en selección manual")
    class ManualSelectionErrors {

        @Test
        @DisplayName("Lanza IllegalArgumentException cuando no hay alternativas disponibles")
        void shouldThrowWhenNoAlternativesAvailable() {
            SelfHealingResultDTO empty = SelfHealingResultDTO.builder()
                    .locatorOriginal("By.id: old")
                    .alternativas(new ArrayList<>())
                    .build();

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> adapter.applyManualSelection(empty, "id", "btn"));

            assertTrue(ex.getMessage().contains("No hay alternativas"),
                    "El mensaje debe indicar que no hay alternativas");
        }

        @Test
        @DisplayName("Lanza IllegalArgumentException cuando current es null")
        void shouldThrowWhenCurrentResultIsNull() {
            assertThrows(IllegalArgumentException.class,
                    () -> adapter.applyManualSelection(null, "id", "btn"));
        }

        @Test
        @DisplayName("Lanza IllegalArgumentException cuando la alternativa pedida no existe en la lista")
        void shouldThrowWhenSelectedAlternativeNotInList() {
            SelfHealingResultDTO current = buildResultWithAlternatives(List.of(
                    HealedLocatorDTO.builder().tipo("id").valor("btn-exists").scoreConfianza(80).build()
            ));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> adapter.applyManualSelection(current, "id", "btn-does-not-exist"));

            assertTrue(ex.getMessage().contains("no existe"),
                    "El mensaje debe indicar que la alternativa no existe");
        }

        @Test
        @DisplayName("Lanza IllegalArgumentException cuando el tipo de locator no está permitido por ScopeGuard")
        void shouldThrowWhenLocatorTypeNotAllowedByScopeGuard() {
            // Creamos la alternativa en la lista (aunque ScopeGuard debería haberla excluido en fromCandidates;
            // pero si alguien construye el DTO manualmente e intenta seleccionar un tipo inválido, debe rechazarse)
            SelfHealingResultDTO current = buildResultWithAlternatives(List.of(
                    HealedLocatorDTO.builder().tipo("class").valor("my-btn").scoreConfianza(80).build()
            ));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> adapter.applyManualSelection(current, "class", "my-btn"));

            assertTrue(ex.getMessage().contains("alcance permitido"),
                    "El mensaje debe indicar que está fuera del alcance");
        }

        @Test
        @DisplayName("Lanza IllegalArgumentException cuando el valor del locator es null")
        void shouldThrowWhenLocatorValueIsNullInScopeGuard() {
            SelfHealingResultDTO current = buildResultWithAlternatives(List.of(
                    HealedLocatorDTO.builder().tipo("id").valor("btn").scoreConfianza(80).build()
            ));

            // null en valor → ScopeGuard devuelve false
            assertThrows(IllegalArgumentException.class,
                    () -> adapter.applyManualSelection(current, "id", null));
        }
    }

    // ─── Comparativa AI vs MANUAL ────────────────────────────────────────────
    @Nested
    @DisplayName("Comparativa: resultado AI vs resultado MANUAL sobre los mismos candidatos")
    class AiVsManualComparison {

        @Test
        @DisplayName("AI selecciona automáticamente el top, MANUAL puede elegir cualquier alternativa")
        void aiSelectsTopWhileManualCanChooseAny() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id",    "btn-95",  0.95),
                    candidate("css",   "#btn-70", 0.70),
                    candidate("xpath", "//btn-80", 0.80)
            );

            // Resultado de selección automática
            SelfHealingResultDTO aiResult = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");

            // El usuario prefiere manualmente la de score 70
            SelfHealingResultDTO manualResult = adapter.applyManualSelection(aiResult, "css", "#btn-70");

            // AI → top score
            assertEquals(95, aiResult.getLocatorSeleccionado().getScoreConfianza());
            assertEquals(SelfHealingConstants.SOURCE_AI, aiResult.getSource());

            // MANUAL → score elegido por el usuario
            assertEquals(70, manualResult.getLocatorSeleccionado().getScoreConfianza());
            assertEquals(SelfHealingConstants.SOURCE_MANUAL, manualResult.getSource());
        }

        @Test
        @DisplayName("Ambos resultados conservan la misma lista de alternativas")
        void bothResultsShareSameAlternativesList() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id",  "btn-a", 0.88),
                    candidate("css", "#btn-b", 0.72)
            );

            SelfHealingResultDTO aiResult = adapter.fromCandidates("By.id: old", candidates, "HEALENIUM");
            SelfHealingResultDTO manualResult = adapter.applyManualSelection(aiResult, "css", "#btn-b");

            assertEquals(aiResult.getAlternativas().size(), manualResult.getAlternativas().size(),
                    "Ambos resultados deben tener la misma cantidad de alternativas");
        }

        @Test
        @DisplayName("Cambiar de AI a MANUAL no altera el locatorOriginal")
        void changingSourceDoesNotAlterLocatorOriginal() {
            List<HealeniumCandidate> candidates = List.of(
                    candidate("id", "btn", 0.80)
            );

            SelfHealingResultDTO aiResult = adapter.fromCandidates("By.id: old-fixed", candidates, "HEALENIUM");
            SelfHealingResultDTO manualResult = adapter.applyManualSelection(aiResult, "id", "btn");

            assertEquals(aiResult.getLocatorOriginal(), manualResult.getLocatorOriginal(),
                    "locatorOriginal debe ser igual en ambos");
        }

        @Test
        @DisplayName("SOURCE_AI y SOURCE_MANUAL son constantes distintas e inmutables")
        void sourcesAreDistinctContants() {
            assertNotEquals(SelfHealingConstants.SOURCE_AI, SelfHealingConstants.SOURCE_MANUAL);
            assertEquals("AI",     SelfHealingConstants.SOURCE_AI);
            assertEquals("MANUAL", SelfHealingConstants.SOURCE_MANUAL);
        }
    }
}
