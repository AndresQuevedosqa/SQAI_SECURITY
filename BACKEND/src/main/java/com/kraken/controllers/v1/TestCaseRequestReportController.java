package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.responses.v1.TestCaseRequestResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.TestCaseRequestReportServiceInterface;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Controlador REST para la generación de reportes sobre solicitudes de casos de prueba.
 * Expone endpoints que permiten:
 *   <li>Obtener un reporte de efectividad de las solicitudes de casos de prueba en un rango de fechas, con opción de filtrar por usuario creador.</li>
 */
@RestController
@RequestMapping("/api/v1/test-case-requests/reports")
@RequiredArgsConstructor
public class TestCaseRequestReportController {

    private final TestCaseRequestReportServiceInterface service;

    @GetMapping("/efectividad")
    @RequirePermission(Permission.EFFECTIVENESS_REPORTS_INDEX)
    public ResponseEntity<List<TestCaseRequestResponseDTO>> effectiveness(
            @RequestParam("fecha_desde") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("fecha_hasta") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(value = "created_by", required = false) String createdBy) {
        return ResponseEntity.ok(service.getEffectiveness(from, to, createdBy));
    }

    @GetMapping("/calidad")
    @RequirePermission(Permission.QUALITY_REPORTS_INDEX)
    public ResponseEntity<List<TestCaseRequestResponseDTO>> quality(
            @RequestParam("fecha_desde") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("fecha_hasta") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(value = "created_by", required = false) String createdBy) {
        return ResponseEntity.ok(service.getQuality(from, to, createdBy));
    }
}

