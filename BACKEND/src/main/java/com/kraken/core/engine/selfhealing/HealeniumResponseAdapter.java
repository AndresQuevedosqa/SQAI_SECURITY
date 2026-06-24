package com.kraken.core.engine.selfhealing;

import com.kraken.dto.responses.v1.HealedLocatorDTO;
import com.kraken.dto.responses.v1.SelfHealingResultDTO;
import com.kraken.enums.SelfHealingConstants;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Component
public class HealeniumResponseAdapter {

    private final SelfHealingScopeGuard scopeGuard = new SelfHealingScopeGuard();

    public SelfHealingResultDTO fromCandidates(String locatorOriginal,
                                               List<HealeniumCandidate> candidates,
                                               String estrategia) {
        List<HealedLocatorDTO> alternativas = new ArrayList<>();

        if (candidates != null) {
            for (HealeniumCandidate candidate : candidates) {
                if (candidate == null) {
                    continue;
                }
                int normalizedScore = normalizeScore(candidate.getPathSimilarityScore());
                if (normalizedScore < SelfHealingConstants.MIN_CONFIDENCE_SCORE) {
                    continue;
                }
                if (!scopeGuard.isAllowedAlternative(candidate.getTipo(), candidate.getValor())) {
                    continue;
                }
                alternativas.add(HealedLocatorDTO.builder()
                        .tipo(candidate.getTipo())
                        .valor(candidate.getValor())
                        .scoreConfianza(normalizedScore)
                        .build());
            }
        }

        alternativas.sort(Comparator.comparing(HealedLocatorDTO::getScoreConfianza).reversed());

        HealedLocatorDTO seleccionado = alternativas.isEmpty() ? null : alternativas.get(0);
        Integer scoreSeleccionado = seleccionado == null ? null : seleccionado.getScoreConfianza();

        return SelfHealingResultDTO.builder()
                .locatorOriginal(locatorOriginal)
                .alternativas(alternativas)
                .locatorSeleccionado(seleccionado)
                .source(seleccionado == null ? null : SelfHealingConstants.SOURCE_AI)
                .nivelConfianza(buildConfidenceLevel(scoreSeleccionado))
                .requiereValidacion(requiresValidation(scoreSeleccionado))
                .estrategia(estrategia)
                .build();
    }

    public SelfHealingResultDTO applyManualSelection(SelfHealingResultDTO current,
                                                     String tipo,
                                                     String valor) {
        if (current == null || current.getAlternativas() == null || current.getAlternativas().isEmpty()) {
            throw new IllegalArgumentException("No hay alternativas disponibles para selección manual");
        }
        if (!scopeGuard.isAllowedAlternative(tipo, valor)) {
            throw new IllegalArgumentException("La alternativa manual está fuera del alcance permitido para self-healing");
        }

        HealedLocatorDTO selected = current.getAlternativas().stream()
                .filter(item -> matches(item.getTipo(), tipo) && matches(item.getValor(), valor))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("La alternativa seleccionada no existe en la lista vigente"));

        Integer score = selected.getScoreConfianza();
        return SelfHealingResultDTO.builder()
                .locatorOriginal(current.getLocatorOriginal())
                .alternativas(current.getAlternativas())
                .locatorSeleccionado(selected)
                .source(SelfHealingConstants.SOURCE_MANUAL)
                .nivelConfianza(buildConfidenceLevel(score))
                .requiereValidacion(requiresValidation(score))
                .estrategia(current.getEstrategia())
                .build();
    }

    public SelfHealingResultDTO fromRawPayload(String locatorOriginal,
                                               List<Map<String, Object>> rawCandidates,
                                               String estrategia) {
        List<HealeniumCandidate> candidates = new ArrayList<>();
        if (rawCandidates != null) {
            for (Map<String, Object> raw : rawCandidates) {
                if (raw == null) {
                    continue;
                }

                String tipo = asString(raw.get("tipo"));
                if (isBlank(tipo)) {
                    tipo = asString(raw.get("type"));
                }
                if (isBlank(tipo)) {
                    tipo = asString(raw.get("locatorType"));
                }

                String valor = asString(raw.get("valor"));
                if (isBlank(valor)) {
                    valor = asString(raw.get("value"));
                }
                if (isBlank(valor)) {
                    valor = asString(raw.get("locatorValue"));
                }

                Double score = asDouble(raw.get("score"));
                if (score == null) {
                    score = asDouble(raw.get("pathSimilarity"));
                }
                if (score == null) {
                    score = asDouble(raw.get("pathSimilarityScore"));
                }

                candidates.add(HealeniumCandidate.builder()
                        .tipo(tipo)
                        .valor(valor)
                        .pathSimilarityScore(score)
                        .build());
            }
        }

        return fromCandidates(locatorOriginal, candidates, estrategia);
    }

    private int normalizeScore(Double rawScore) {
        if (rawScore == null) {
            return 0;
        }

        double normalized = rawScore;
        if (rawScore <= 1.0d) {
            normalized = rawScore * 100.0d;
        }

        if (normalized < 0d) {
            normalized = 0d;
        }
        if (normalized > 100d) {
            normalized = 100d;
        }

        return (int) Math.round(normalized);
    }

    private String buildConfidenceLevel(Integer score) {
        if (score == null) {
            return "bajo";
        }
        if (score >= 85) {
            return "alto";
        }
        if (score >= 70) {
            return "medio";
        }
        return "bajo";
    }

    private boolean requiresValidation(Integer score) {
        if (score == null) {
            return true;
        }
        return score < 85;
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Double asDouble(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private boolean matches(String left, String right) {
        if (left == null || right == null) {
            return false;
        }
        return left.trim().equalsIgnoreCase(right.trim());
    }
}
