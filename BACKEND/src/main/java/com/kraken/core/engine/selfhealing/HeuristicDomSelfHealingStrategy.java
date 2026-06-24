package com.kraken.core.engine.selfhealing;

import com.kraken.dto.responses.v1.SelfHealingResultDTO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class HeuristicDomSelfHealingStrategy implements SelfHealingStrategy {

    private final HealeniumResponseAdapter adapter;

    public HeuristicDomSelfHealingStrategy(HealeniumResponseAdapter adapter) {
        this.adapter = adapter;
    }

    @Override
    public String getName() {
        return "HEURISTIC_DOM";
    }

    @Override
    public SelfHealingResultDTO heal(String locatorOriginal, List<Map<String, Object>> domCandidates) {
        List<HealeniumCandidate> candidates = new ArrayList<>();
        if (domCandidates != null) {
            for (Map<String, Object> raw : domCandidates) {
                if (raw == null) {
                    continue;
                }

                String tipo = pickFirst(raw, "tipo", "type", "locatorType");
                String valor = pickFirst(raw, "valor", "value", "locatorValue");

                int heuristicScore = buildHeuristicScore(tipo, valor, raw);
                candidates.add(HealeniumCandidate.builder()
                        .tipo(tipo)
                        .valor(valor)
                        .pathSimilarityScore((double) heuristicScore)
                        .build());
            }
        }

        return adapter.fromCandidates(locatorOriginal, candidates, getName());
    }

    private int buildHeuristicScore(String tipo, String valor, Map<String, Object> raw) {
        int score = 40;
        String normalizedType = tipo == null ? "" : tipo.trim().toLowerCase();

        if ("id".equals(normalizedType)) {
            score += 35;
        } else if ("name".equals(normalizedType)) {
            score += 30;
        } else if ("css".equals(normalizedType) || "css selector".equals(normalizedType)) {
            score += 25;
        } else if ("xpath".equals(normalizedType)) {
            score += 20;
        } else if ("text".equals(normalizedType) || "texto visible".equals(normalizedType)) {
            score += 15;
        }

        if (asBoolean(raw.get("unique"))) {
            score += 20;
        }

        if (asBoolean(raw.get("stable"))) {
            score += 10;
        }

        Integer domSimilarity = asInteger(raw.get("score"));
        if (domSimilarity == null) {
            domSimilarity = asInteger(raw.get("pathSimilarityScore"));
        }
        if (domSimilarity != null) {
            score = Math.max(score, domSimilarity);
        }

        if (asBoolean(raw.get("semanticMatch"))) {
            score += 12;
        }

        if (asBoolean(raw.get("editable"))) {
            score += 8;
        }

        if (asBoolean(raw.get("clickable"))) {
            score += 6;
        }

        if (asBoolean(raw.get("visible"))) {
            score += 5;
        }

        if (valor != null) {
            String normalizedValue = valor.trim().toLowerCase();
            if (normalizedValue.contains("data-testid") || normalizedValue.contains("aria-label")) {
                score += 10;
            }
            if (normalizedValue.matches(".*(\\d{4,}|tmp|random|session|dynamic).*")) {
                score -= 20;
            }
            if (normalizedValue.length() < 3) {
                score -= 10;
            }
        }

        if (score < 0) {
            return 0;
        }
        if (score > 100) {
            return 100;
        }
        return score;
    }

    private Integer asInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String pickFirst(Map<String, Object> raw, String... keys) {
        for (String key : keys) {
            Object value = raw.get(key);
            if (value != null) {
                String str = String.valueOf(value).trim();
                if (!str.isEmpty()) {
                    return str;
                }
            }
        }
        return null;
    }

    private boolean asBoolean(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value == null) {
            return false;
        }
        return Boolean.parseBoolean(String.valueOf(value));
    }
}
