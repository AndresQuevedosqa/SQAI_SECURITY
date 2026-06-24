package com.kraken.utilities;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
/**
 * Utilidad para el manejo centralizado de logs en la aplicación.
 * Esta clase proporciona métodos estáticos para registrar mensajes de información y errores
 * utilizando la librería {@link org.apache.logging.log4j.LogManager} y {@link org.apache.logging.log4j.Logger}.
 */

public class LoggerUtil {
    private static final Logger logger = LogManager.getLogger(LoggerUtil.class);

    public static void info(String message) {
        logger.info(message);
    }

    public static void error(String message, Throwable t) {
        logger.error(message, t);
    }
}
