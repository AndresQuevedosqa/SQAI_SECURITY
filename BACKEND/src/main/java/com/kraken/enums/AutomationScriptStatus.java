package com.kraken.enums;

public enum AutomationScriptStatus {
    PASS,
    PASS_WITH_HEALING,
    FAIL;

    public boolean isFinalSuccess() {
        return this == PASS || this == PASS_WITH_HEALING;
    }
}
