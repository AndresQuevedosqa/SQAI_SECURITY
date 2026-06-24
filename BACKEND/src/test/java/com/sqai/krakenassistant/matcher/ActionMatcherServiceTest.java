package com.sqai.krakenassistant.matcher;

import com.sqai.krakenassistant.adapter.AiStep;
import com.sqai.krakenassistant.dto.StepStatus;
import com.sqai.krakenassistant.entity.KrakenActionCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cobertura unitaria de ActionMatcherService — cascada de 4 pasos:
 *   Paso 0: "NINGUNA" → UNMAPPED directo
 *   Paso 1: suggested_action_label exacto → MAPPED
 *   Paso 2: texto del paso exacto → MAPPED
 *   Paso 3: semántico → MAPPED (1 match) / AMBIGUOUS (>1) / UNMAPPED (0)
 */
class ActionMatcherServiceTest {

    private ActionMatcherService service;
    private List<KrakenActionCatalog> catalog;

    @BeforeEach
    void setUp() {
        service = new ActionMatcherService();

        catalog = List.of(
            action("ACT-002", "Click en elemento",         "click,hacer,presionar,pulsar,boton,enlace"),
            action("ACT-003", "Ingresar texto en campo",   "ingresar,escribir,digitar,texto,campo,input,llenar"),
            action("ACT-006", "Esperar elemento visible",  "esperar,elemento,visible,aparecer,cargar,wait"),
            action("ACT-014", "Click en elemento por texto","click,texto,link,enlace,boton,elemento,nombre")
        );
    }

    // ─── Paso 0 ───────────────────────────────────────────────────────────────

    @Test
    void paso0_ninguna_mapea_a_unmapped() {
        AiStep step = step(1, "Ir al menú Reportes", "NINGUNA");

        MappingResult result = service.match(List.of(step), catalog);

        assertThat(result.getSteps()).hasSize(1);
        assertThat(result.getSteps().get(0).getStatus()).isEqualTo(StepStatus.UNMAPPED);
        assertThat(result.getUnmappedCount()).isEqualTo(1);
        assertThat(result.getMappedCount()).isZero();

        System.out.println("[Paso-0] NINGUNA → UNMAPPED ✓");
    }

    @Test
    void paso0_ninguna_es_case_insensitive() {
        AiStep lower  = step(1, "Acción desconocida", "ninguna");
        AiStep mixed  = step(2, "Otra acción",        "Ninguna");

        MappingResult r1 = service.match(List.of(lower), catalog);
        MappingResult r2 = service.match(List.of(mixed), catalog);

        assertThat(r1.getSteps().get(0).getStatus()).isEqualTo(StepStatus.UNMAPPED);
        assertThat(r2.getSteps().get(0).getStatus()).isEqualTo(StepStatus.UNMAPPED);

        System.out.println("[Paso-0] NINGUNA case-insensitive ✓");
    }

    // ─── Paso 1 ───────────────────────────────────────────────────────────────

    @Test
    void paso1_suggestedLabel_exacto_mapea_directamente() {
        AiStep step = step(1, "Hacer click en el menú Facturas", "Click en elemento por texto");

        MappingResult result = service.match(List.of(step), catalog);

        assertThat(result.getSteps().get(0).getStatus()).isEqualTo(StepStatus.MAPPED);
        assertThat(result.getSteps().get(0).getActionId()).isEqualTo("ACT-014");
        assertThat(result.getMappedCount()).isEqualTo(1);

        System.out.println("[Paso-1] suggested_action_label exacto → MAPPED ✓");
    }

    @Test
    void paso1_suggestedLabel_incorrecto_cae_al_semantico() {
        // LLM sugirió un label que no existe → debe caer al Paso 3 y resolver por keywords
        AiStep step = step(1, "Esperar que cargue el elemento", "Label Inexistente");

        MappingResult result = service.match(List.of(step), catalog);

        // "esperar" y "elemento" matchean solo ACT-006
        assertThat(result.getSteps().get(0).getStatus()).isEqualTo(StepStatus.MAPPED);
        assertThat(result.getSteps().get(0).getActionId()).isEqualTo("ACT-006");

        System.out.println("[Paso-1] suggested_action_label inválido cae a semántico ✓");
    }

    // ─── Paso 2 ───────────────────────────────────────────────────────────────

    @Test
    void paso2_texto_del_paso_igual_al_label_mapea() {
        AiStep step = step(1, "Esperar elemento visible", null);

        MappingResult result = service.match(List.of(step), catalog);

        assertThat(result.getSteps().get(0).getStatus()).isEqualTo(StepStatus.MAPPED);
        assertThat(result.getSteps().get(0).getActionId()).isEqualTo("ACT-006");

        System.out.println("[Paso-2] texto exacto igual a label → MAPPED ✓");
    }

    // ─── Paso 3 — semántico ───────────────────────────────────────────────────

    @Test
    void paso3_un_match_semantico_mapea() {
        AiStep step = step(1, "Ingresar usuario en el campo de texto", null);

        MappingResult result = service.match(List.of(step), catalog);

        assertThat(result.getSteps().get(0).getStatus()).isEqualTo(StepStatus.MAPPED);
        assertThat(result.getSteps().get(0).getActionId()).isEqualTo("ACT-003");

        System.out.println("[Paso-3] 1 match semántico → MAPPED ✓");
    }

    @Test
    void paso3_multiples_matches_semanticos_dan_ambiguous() {
        // "click" y "elemento" aparecen en ACT-002 y ACT-014 → AMBIGUOUS
        AiStep step = step(1, "Hacer click en el elemento de la lista", null);

        MappingResult result = service.match(List.of(step), catalog);

        assertThat(result.getSteps().get(0).getStatus()).isEqualTo(StepStatus.AMBIGUOUS);
        assertThat(result.getAmbiguousCount()).isEqualTo(1);
        assertThat(result.getSteps().get(0).getCandidates()).hasSizeGreaterThan(1);

        System.out.println("[Paso-3] múltiples matches → AMBIGUOUS ✓");
    }

    @Test
    void paso3_sin_match_da_unmapped() {
        AiStep step = step(1, "Descargar el reporte en formato PDF", null);

        MappingResult result = service.match(List.of(step), catalog);

        assertThat(result.getSteps().get(0).getStatus()).isEqualTo(StepStatus.UNMAPPED);
        assertThat(result.getUnmappedCount()).isEqualTo(1);

        System.out.println("[Paso-3] sin match → UNMAPPED ✓");
    }

    // ─── Contadores y mezcla de pasos ─────────────────────────────────────────

    @Test
    void contadores_correctos_con_pasos_mixtos() {
        List<AiStep> steps = List.of(
            step(1, "Hacer click en el menú Facturas", "Click en elemento por texto"),  // MAPPED (paso1)
            step(2, "Descargar reporte PDF",           "NINGUNA"),                       // UNMAPPED (paso0)
            step(3, "Ingresar texto en el campo",      null)                             // MAPPED (paso2)
        );

        MappingResult result = service.match(steps, catalog);

        assertThat(result.getMappedCount()).isEqualTo(2);
        assertThat(result.getUnmappedCount()).isEqualTo(1);
        assertThat(result.getAmbiguousCount()).isZero();
        assertThat(result.getSteps()).hasSize(3);

        System.out.println("[Contadores] 2 MAPPED, 1 UNMAPPED, 0 AMBIGUOUS ✓");
    }

    @Test
    void normalizacion_acentos_no_impide_match_semantico() {
        // "espérar" con acento debe normalizar igual que "esperar"
        AiStep step = step(1, "Espérar que el elemento cargué", null);

        MappingResult result = service.match(List.of(step), catalog);

        assertThat(result.getSteps().get(0).getStatus()).isEqualTo(StepStatus.MAPPED);
        assertThat(result.getSteps().get(0).getActionId()).isEqualTo("ACT-006");

        System.out.println("[Normalizacion] acentos normalizados en texto → match ✓");
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private AiStep step(int order, String text, String suggestedLabel) {
        AiStep s = new AiStep();
        s.setOrder(order);
        s.setText(text);
        s.setSuggestedActionLabel(suggestedLabel);
        return s;
    }

    private KrakenActionCatalog action(String id, String label, String keywords) {
        KrakenActionCatalog a = new KrakenActionCatalog();
        a.setActionId(id);
        a.setActionLabel(label);
        a.setSemanticKeywords(keywords);
        return a;
    }
}
