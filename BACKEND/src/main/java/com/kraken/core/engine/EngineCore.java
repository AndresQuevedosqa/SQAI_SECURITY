package com.kraken.core.engine;

import com.kraken.utilities.LoggerUtil;

public class EngineCore {
    public void startEngine() {
        LoggerUtil.info("Starting the EngineCore...");
    }

    public void stopEngine() {
        LoggerUtil.info("Stopping the EngineCore...");
    }

    public int addNumbers(int a, int b) {
        LoggerUtil.info("Adding numbers: " + a + " + " + b);
        return a + b;
    }

    public int subtractNumbers(int a, int b) {
        LoggerUtil.info("Subtracting numbers: " + a + " - " + b);
        return a - b;
    }
}