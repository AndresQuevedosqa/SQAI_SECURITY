package com.sqai.krakenassistant.matcher;

import com.sqai.krakenassistant.adapter.AiStep;
import com.sqai.krakenassistant.dto.ActionCandidate;
import com.sqai.krakenassistant.dto.GeneratedStep;
import com.sqai.krakenassistant.dto.StepStatus;
import com.sqai.krakenassistant.entity.KrakenActionCatalog;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Mapea los pasos del LLM contra el catálogo de acciones Kraken (spec §4.6).
 * Lógica: suggested_action_label exacto → label exacto → semántico → AMBIGUOUS → UNMAPPED
 */
@Service
public class ActionMatcherService {

    public MappingResult match(List<AiStep> aiSteps, List<KrakenActionCatalog> catalog) {
        List<GeneratedStep> results = new ArrayList<>();
        int mapped = 0, ambiguous = 0, unmapped = 0;

        for (AiStep step : aiSteps) {
            GeneratedStep generated = new GeneratedStep();
            generated.setOrder(step.getOrder());
            generated.setOriginalText(step.getText());

            // 0. LLM indicó explícitamente que ninguna acción del catálogo aplica → UNMAPPED directo
            if ("NINGUNA".equalsIgnoreCase(step.getSuggestedActionLabel())) {
                generated.setStatus(StepStatus.UNMAPPED);
                results.add(generated);
                unmapped++;
                continue;
            }

            // 1. Si el LLM sugirió un label, intentar exacto sobre ese hint primero
            if (step.getSuggestedActionLabel() != null && !step.getSuggestedActionLabel().isBlank()) {
                KrakenActionCatalog exact = findExactByLabel(step.getSuggestedActionLabel(), catalog);
                if (exact != null) {
                    mapToMapped(generated, exact);
                    results.add(generated);
                    mapped++;
                    continue;
                }
            }

            // 2. Matching exacto sobre el texto del paso
            KrakenActionCatalog exactByText = findExactByLabel(step.getText(), catalog);
            if (exactByText != null) {
                mapToMapped(generated, exactByText);
                results.add(generated);
                mapped++;
                continue;
            }

            // 3. Matching semántico por keywords del catálogo
            List<KrakenActionCatalog> semanticMatches = findSemanticMatches(step.getText(), catalog);

            if (semanticMatches.size() == 1) {
                mapToMapped(generated, semanticMatches.get(0));
                results.add(generated);
                mapped++;
            } else if (semanticMatches.size() > 1) {
                generated.setStatus(StepStatus.AMBIGUOUS);
                generated.setCandidates(semanticMatches.stream()
                        .map(a -> new ActionCandidate(a.getActionId(), a.getActionLabel()))
                        .collect(Collectors.toList()));
                results.add(generated);
                ambiguous++;
            } else {
                generated.setStatus(StepStatus.UNMAPPED);
                results.add(generated);
                unmapped++;
            }
        }

        return new MappingResult(results, mapped, ambiguous, unmapped);
    }

    private void mapToMapped(GeneratedStep step, KrakenActionCatalog action) {
        step.setStatus(StepStatus.MAPPED);
        step.setActionId(action.getActionId());
        step.setActionLabel(action.getActionLabel());
    }

    private KrakenActionCatalog findExactByLabel(String text, List<KrakenActionCatalog> catalog) {
        if (text == null || text.isBlank()) return null;
        String normalized = text.trim().toLowerCase();
        return catalog.stream()
                .filter(a -> a.getActionLabel().trim().toLowerCase().equals(normalized))
                .findFirst()
                .orElse(null);
    }

    private List<KrakenActionCatalog> findSemanticMatches(String text, List<KrakenActionCatalog> catalog) {
        if (text == null || text.isBlank()) return List.of();
        String normalizedText = normalize(text);

        return catalog.stream()
                .filter(action -> {
                    if (action.getSemanticKeywords() == null || action.getSemanticKeywords().isBlank()) {
                        return false;
                    }
                    return Arrays.stream(action.getSemanticKeywords().split(","))
                            .map(String::trim)
                            .filter(kw -> !kw.isEmpty())
                            .anyMatch(keyword -> normalizedText.contains(normalize(keyword)));
                })
                .collect(Collectors.toList());
    }

    private String normalize(String text) {
        return text.toLowerCase()
                .replaceAll("[áàä]", "a")
                .replaceAll("[éèë]", "e")
                .replaceAll("[íìï]", "i")
                .replaceAll("[óòö]", "o")
                .replaceAll("[úùü]", "u")
                .replaceAll("[ñ]", "n")
                .trim();
    }
}