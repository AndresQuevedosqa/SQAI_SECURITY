package com.kraken.tests;

import org.openqa.selenium.WebDriver;
/**
 * Clase utilitaria para la gestión del objeto en pruebas automatizadas.
 * Centraliza la creación y acceso al driver de Selenium, permitiendo que diferentes clases dentro del paquete de pruebas lo utilicen de manera consistente.
 */

public class DriverManager {

    private static WebDriver driver;
    private static final ThreadLocal<String> executionId = new ThreadLocal<>();
    private static final ThreadLocal<String> testAutomationName = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> selfHealingEnabled = new ThreadLocal<>();

    public static WebDriver getDriver() {
        return driver;
    }

    public static void setDriver(WebDriver driver) {
        DriverManager.driver = driver;
    }

    public static void setExecutionContext(String currentExecutionId, String currentTestAutomationName) {
        executionId.set(currentExecutionId);
        testAutomationName.set(currentTestAutomationName);
    }

    public static String getExecutionId() {
        return executionId.get();
    }

    public static String getTestAutomationName() {
        return testAutomationName.get();
    }

    public static void setSelfHealingEnabled(boolean enabled) {
        selfHealingEnabled.set(enabled);
    }

    public static boolean isSelfHealingEnabled() {
        Boolean value = selfHealingEnabled.get();
        return value != null && value;
    }

    public static void clearExecutionContext() {
        executionId.remove();
        testAutomationName.remove();
        selfHealingEnabled.remove();
    }
}
