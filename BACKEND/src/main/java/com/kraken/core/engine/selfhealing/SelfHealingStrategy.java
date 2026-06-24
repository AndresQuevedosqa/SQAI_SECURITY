package com.kraken.core.engine.selfhealing;

import com.kraken.dto.responses.v1.SelfHealingResultDTO;

import java.util.List;
import java.util.Map;

public interface SelfHealingStrategy {

    String getName();

    SelfHealingResultDTO heal(String locatorOriginal, List<Map<String, Object>> domCandidates);
}
