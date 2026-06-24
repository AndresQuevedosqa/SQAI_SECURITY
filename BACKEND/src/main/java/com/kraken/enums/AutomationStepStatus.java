package com.kraken.enums;

public enum AutomationStepStatus {
    EXECUTED,
    FAILED,
    HEALED,
    HEALED_WARNING,
    HEALING_FAILED;

    public boolean isSuccessful() {
        return this == EXECUTED || this == HEALED || this == HEALED_WARNING;
    }
}
