package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.enums.Permission;
import com.kraken.services.v1.TestAutomationDownloadServiceInterface;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controlador REST para la descarga de automatizaciones de pruebas.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Descargar un archivo de automatización específico por su ID.</li>
 *   <li>Descargar todas las automatizaciones empaquetadas en un archivo ZIP.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/test-automations")
@RequiredArgsConstructor
public class TestAutomationDownloadController {

    private final TestAutomationDownloadServiceInterface downloadService;

    @GetMapping("/{id}/download")
    @RequirePermission(Permission.AUTOMATIONS_DOWNLOAD)
    public ResponseEntity<Resource> downloadSingle(@PathVariable String id) {
        Resource file = downloadService.getTestAutomationAsResource(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.getFilename() + "\"")
                .contentType(MediaType.TEXT_PLAIN)
                .body(file);
    }

    @GetMapping("/download")
    @RequirePermission(Permission.AUTOMATIONS_DOWNLOAD_ALL)
    public ResponseEntity<Resource> downloadAll() {
        Resource zip = downloadService.getAllTestAutomationsAsZip();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"features.zip\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(zip);
    }
}
