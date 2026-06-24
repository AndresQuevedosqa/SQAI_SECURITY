package com.kraken.core.engine.selfhealing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HealeniumCandidate {
    private String tipo;
    private String valor;
    private Double pathSimilarityScore;
}
