package com.kraken.utilities;

import java.time.*;
import java.time.format.DateTimeFormatter;

/**
 * Utilitario para conversión y formateo de timestamps con soporte a zona horaria local.
 * Convierte timestamps UTC de la base de datos a hora local de Bogotá (America/Bogota).
 */
public class DateUtil {

    private static final ZoneId LOCAL_ZONE = ZoneId.of("America/Bogota");
    private static final DateTimeFormatter FORMATTER_DISPLAY =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final DateTimeFormatter FORMATTER_ISO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    /**
     * Convierte un LocalDateTime (asumido como UTC) a hora local de Bogotá
     * y devuelve formateado como "dd/MM/yyyy HH:mm:ss".
     * 
     * @param utcDateTime LocalDateTime en UTC (tal como viene de la BD)
     * @return String formateado en hora local: "dd/MM/yyyy HH:mm:ss"
     */
    public static String toLocalFormatted(LocalDateTime utcDateTime) {
        if (utcDateTime == null) {
            return null;
        }

        // Interpretar como UTC y convertir a zona local
        ZonedDateTime utc = utcDateTime.atZone(ZoneId.of("UTC"));
        ZonedDateTime local = utc.withZoneSameInstant(LOCAL_ZONE);

        return local.format(FORMATTER_DISPLAY);
    }

    /**
     * Convierte un LocalDateTime (asumido como UTC) a hora local de Bogotá
     * y devuelve formateado como "yyyy-MM-dd'T'HH:mm:ss" (ISO sin timezone).
     * 
     * @param utcDateTime LocalDateTime en UTC (tal como viene de la BD)
     * @return String formateado en hora local: "yyyy-MM-dd'T'HH:mm:ss"
     */
    public static String toLocalFormattedISO(LocalDateTime utcDateTime) {
        if (utcDateTime == null) {
            return null;
        }

        // Interpretar como UTC y convertir a zona local
        ZonedDateTime utc = utcDateTime.atZone(ZoneId.of("UTC"));
        ZonedDateTime local = utc.withZoneSameInstant(LOCAL_ZONE);

        return local.format(FORMATTER_ISO);
    }

    /**
     * Devuelve el LocalDateTime convertido a zona local de Bogotá.
     * 
     * @param utcDateTime LocalDateTime en UTC (tal como viene de la BD)
     * @return LocalDateTime en zona local de Bogotá
     */
    public static LocalDateTime toLocalDateTime(LocalDateTime utcDateTime) {
        if (utcDateTime == null) {
            return null;
        }

        ZonedDateTime utc = utcDateTime.atZone(ZoneId.of("UTC"));
        ZonedDateTime local = utc.withZoneSameInstant(LOCAL_ZONE);

        return local.toLocalDateTime();
    }
}
