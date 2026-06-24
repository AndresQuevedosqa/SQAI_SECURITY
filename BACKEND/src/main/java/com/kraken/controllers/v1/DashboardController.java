package com.kraken.controllers.v1;

import com.kraken.dto.responses.v1.DashboardStatsResponseDTO;
import com.kraken.dto.responses.v1.HistoricalStatsDTO;
import com.kraken.dto.responses.v1.HourlyExecutionStatsDTO;
import com.kraken.dto.responses.v1.PlatformStatsDTO;
import com.kraken.services.v1.DashboardServiceInterface;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import java.util.List;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST para estadísticas del dashboard.
 * Expone endpoints que permiten consultar diferentes métricas relacionadas
 * con la ejecución de pruebas y el uso de la plataforma:
 */

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardServiceInterface dashboardService;

    @GetMapping("/stats")
    public ResponseEntity<DashboardStatsResponseDTO> getTestCasesStats() {
        return ResponseEntity.ok(dashboardService.getTestCasesStatistics());
    }

    @GetMapping("/hourly-stats")
    public ResponseEntity<List<HourlyExecutionStatsDTO>> getHourlyExecutionStats() {
        return ResponseEntity.ok(dashboardService.getHourlyExecutionStats());
    }

    @GetMapping("/historical-stats")
    public ResponseEntity<List<HistoricalStatsDTO>> getHistoricalStats(
            @RequestParam(defaultValue = "12") int monthsBack) {
        return ResponseEntity.ok(dashboardService.getHistoricalStats(monthsBack));
    }

    @GetMapping("/platform-stats")
    public ResponseEntity<List<PlatformStatsDTO>> getPlatformStats(
            @RequestParam int year,
            @RequestParam(required = false) Integer month) {
        return ResponseEntity.ok(dashboardService.getPlatformStats(year, month));
    }
}