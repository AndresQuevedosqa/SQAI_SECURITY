package com.sqai.krakenassistant.security;

public class MaskingResult {

    private final String maskedText;
    private final boolean wasApplied;
    private final boolean unprocessable;

    public MaskingResult(String maskedText, boolean wasApplied, boolean unprocessable) {
        this.maskedText = maskedText;
        this.wasApplied = wasApplied;
        this.unprocessable = unprocessable;
    }

    public String getMaskedText() { return maskedText; }
    public boolean isWasApplied() { return wasApplied; }
    public boolean isUnprocessable() { return unprocessable; }
}