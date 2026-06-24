package com.kraken.enums;

public final class SelfHealingConstants {

    private SelfHealingConstants() {
    }

    /**
     * Umbral minimo de confianza (0-100) para aceptar un candidato del self-healing.
     * Configurable por env var SELFHEALING_MIN_CONFIDENCE_SCORE; default 60 (comportamiento previo).
     * Se lee via System.getenv para funcionar tambien en el path de ejecucion de WebTest,
     * que instancia el adapter con `new` (fuera del contexto Spring).
     */
    public static final int MIN_CONFIDENCE_SCORE = resolveMinConfidenceScore();

    private static int resolveMinConfidenceScore() {
        String v = System.getenv("SELFHEALING_MIN_CONFIDENCE_SCORE");
        if (v != null && !v.isBlank()) {
            try {
                int n = Integer.parseInt(v.trim());
                if (n >= 0 && n <= 100) {
                    return n;
                }
            } catch (NumberFormatException ignored) {
                // valor invalido -> usar default
            }
        }
        return 60;
    }

    public static final String SOURCE_AI = "AI";
    public static final String SOURCE_MANUAL = "MANUAL";

    public static final String STRATEGY_HEALENIUM = "HEALENIUM";
    public static final String STRATEGY_HEURISTIC_DOM = "HEURISTIC_DOM";
}
