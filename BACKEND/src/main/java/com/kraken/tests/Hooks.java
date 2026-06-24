package com.kraken.tests;

import io.cucumber.java.After;
import io.cucumber.java.AfterStep;
import io.cucumber.java.Scenario;
import org.openqa.selenium.*;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Hooks {

    /* ───────── UTIL ───────── */
    private static boolean driverActivo(WebDriver driver) {
        try {
            if (driver == null) {
                return false;
            }
            // Cualquier llamada remota simple válida confirma que la sesión existe,
            // incluso cuando el driver está envuelto por SelfHealingDriver.
            driver.getCurrentUrl();
            return true;
        } catch (Exception e) {
            return false;           // cualquier excepción → sesión inexistente
        }
    }

    /* ───────── CAPTURA POR STEP ───────── */
    @AfterStep(order = 0)           // se ejecuta antes de otros AfterStep
    public void takeScreenshotAfterEachStep(Scenario scenario) {
        WebDriver driver = DriverManager.getDriver();
        if (!driverActivo(driver) || !(driver instanceof TakesScreenshot)) {
            return;                 // sin sesión → no intentes capturar
        }

        // Evidencia embebida en el informe
        byte[] screenshot = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
        scenario.attach(screenshot, "image/png", "step-screenshot");

        // Copia física opcional en /screenshots
        try {
            File src = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
            String safeName = scenario.getName().replaceAll("[^a-zA-Z0-9\\-_]", "_");
            String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS"));
            File dest = new File("screenshots/" + safeName + "_" + ts + ".png");
            dest.getParentFile().mkdirs();
            FileUtils.copyFile(src, dest);
            System.out.println("Captura guardada en: " + dest.getAbsolutePath());
        } catch (IOException e) {
            System.err.println("Error guardando captura física: " + e.getMessage());
        }
    }

    /* ───────── LIMPIEZA FINAL ───────── */
    @After(order = 2)               // se ejecuta después de los AfterStep
    public void tearDown(Scenario scenario) {
        WebDriver driver = DriverManager.getDriver();
        if (driverActivo(driver)) { // si aún vive, ciérralo
            driver.quit();
        }
        DriverManager.setDriver(null); // evita referencias colgantes
    }
}
