package com.kraken.utilities;

import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;

import java.io.File;
import java.io.IOException;
import org.apache.commons.io.FileUtils;
/**
 * Utilidad para la captura de pantallas en pruebas automatizadas con Selenium.
 * Esta clase proporciona un metodo estático para tomar capturas de pantalla del navegador controlado por {@link WebDriver} y guardarlas en un archivo en el sistema de archivos.
 */

public class ScreenshotUtil {
    public static void takeScreenshot(WebDriver driver, String filePath) {
        File srcFile = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
        try {
            FileUtils.copyFile(srcFile, new File(filePath));
        } catch (IOException e) {
            LoggerUtil.error("Failed to save screenshot", e);
        }
    }
}