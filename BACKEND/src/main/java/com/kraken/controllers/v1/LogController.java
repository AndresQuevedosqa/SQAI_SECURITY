package com.kraken.controllers.v1;

import com.kraken.models.LogItem;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Controlador REST para la gestión y consulta de logs de ejecución.
 * Expone endpoints que permiten:
 * Listar los logs disponibles en el directorio
 * En caso de error durante la lectura, devuelve una respuesta con código HTTP 500.
 */

@RestController
@RequestMapping("/api/v1/logs")
public class LogController {

    private static final String LOGS_DIR = "/app/logs";

    @GetMapping("/list")
    public ResponseEntity<List<LogItem>> getLogList() {
        List<LogItem> logs = new ArrayList<>();
        try {
            File baseDir = new File(LOGS_DIR);
            if (!baseDir.exists() || !baseDir.isDirectory()) {
                return ResponseEntity.ok(logs);
            }

            File[] entries = baseDir.listFiles();
            if (entries == null) {
                return ResponseEntity.ok(logs);
            }

            int idCounter = 1;
            for (File entry : entries) {
                if (entry.isDirectory()) {
                    File reportFile = new File(entry, "report.html");
                    if (reportFile.exists()) {
                        LogItem log = new LogItem();
                        log.setId(idCounter++);
                        log.setNombre(entry.getName() + ".feature");
                        log.setTitulo("Reporte de ejecución");
                        log.setFechaCreacion(formatDate(reportFile.lastModified()));
                        log.setRespuesta("{\"estado\": \"generado\"}");
                        logs.add(log);
                    }
                }
            }

            return ResponseEntity.ok(logs);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(logs);
        }
    }

    private String formatDate(long millis) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        return sdf.format(new Date(millis));
    }
}