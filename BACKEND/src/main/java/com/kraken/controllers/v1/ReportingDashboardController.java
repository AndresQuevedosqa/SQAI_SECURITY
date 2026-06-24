package com.kraken.controllers.v1;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.reporting.ReportingDashboardFilterRequestDTO;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.reporting.ReportingDashboardExportService;
import com.kraken.services.v1.reporting.ReportingDashboardService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/dashboard/reporting")
@RequirePermission({Permission.DASHBOARD_LEADER_INDEX, Permission.DASHBOARD_ANALYST_INDEX})
@RequiredArgsConstructor
public class ReportingDashboardController {

    private final ReportingDashboardService reportingDashboardService;
    private final ReportingDashboardExportService reportingDashboardExportService;

    @GetMapping
    public ResponseEntity<ReportingDashboardResponseDTO> getDashboard(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getDashboard(filters));
    }

    @GetMapping("/consolidated")
    public ResponseEntity<ReportingDashboardResponseDTO.ConsolidatedSection> getConsolidated(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getConsolidatedSection(filters));
    }

    @GetMapping("/functional")
    public ResponseEntity<ReportingDashboardResponseDTO.FunctionalSection> getFunctional(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getFunctionalSection(filters));
    }

    @GetMapping("/functional/recent-activity")
    public ResponseEntity<java.util.List<ReportingDashboardResponseDTO.ActivityItem>> getFunctionalRecentActivity(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getFunctionalRecentActivity(filters));
    }

    @GetMapping("/functional/coverage")
    public ResponseEntity<ReportingDashboardResponseDTO.FunctionalCoverageDetail> getFunctionalCoverage(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getFunctionalCoverage(filters));
    }

    @GetMapping("/automation")
    public ResponseEntity<ReportingDashboardResponseDTO.AutomationSection> getAutomation(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getAutomationSection(filters));
    }

    @GetMapping("/automation/history")
    public ResponseEntity<java.util.List<ReportingDashboardResponseDTO.AutomationHistoryBucket>> getAutomationHistory(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getAutomationHistory(filters));
    }

    @GetMapping("/automation/executions")
    public ResponseEntity<java.util.List<ReportingDashboardResponseDTO.AutomationExecutionItem>> getAutomationExecutions(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(reportingDashboardService.getAutomationExecutions(filters, status));
    }

    @GetMapping("/automation/by-status")
    public ResponseEntity<java.util.List<ReportingDashboardResponseDTO.AutomationExecutionItem>> getAutomationExecutionsByStatus(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters,
            @RequestParam String status) {
        return ResponseEntity.ok(reportingDashboardService.getAutomationExecutions(filters, status));
    }

    @GetMapping("/automation/{executionId}/logs")
    public ResponseEntity<String> getAutomationExecutionLog(
            @PathVariable String executionId) {
        return ResponseEntity.ok(reportingDashboardService.getAutomationExecutionLog(executionId));
    }

    @GetMapping("/performance")
    public ResponseEntity<ReportingDashboardResponseDTO.PerformanceSection> getPerformance(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getPerformanceSection(filters));
    }

    @GetMapping("/performance/recent")
    public ResponseEntity<java.util.List<ReportingDashboardResponseDTO.PerformanceReportItem>> getPerformanceRecent(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getPerformanceRecentReports(filters));
    }

    @GetMapping("/security")
    public ResponseEntity<ReportingDashboardResponseDTO.SecuritySection> getSecurity(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getSecuritySection(filters));
    }

    @GetMapping("/security/priorities")
    public ResponseEntity<java.util.List<ReportingDashboardResponseDTO.SecurityPriorityItem>> getSecurityPriorities(
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        return ResponseEntity.ok(reportingDashboardService.getSecurityPriorities(filters));
    }

    @GetMapping("/export/csv")
    @RequirePermission(Permission.REPORTING_DASHBOARD_EXPORT_CSV)
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(defaultValue = "consolidated") String section,
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        byte[] payload = reportingDashboardExportService.exportCsv(section, filters);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(reportingDashboardExportService.buildFilename(section, "csv", filters))
                                .build()
                                .toString())
                .contentType(new MediaType("text", "csv"))
                .body(payload);
    }

    @GetMapping("/export/pdf")
    @RequirePermission(Permission.REPORTING_DASHBOARD_EXPORT_PDF)
    public ResponseEntity<byte[]> exportPdf(
            @RequestParam(defaultValue = "consolidated") String section,
            @ModelAttribute ReportingDashboardFilterRequestDTO filters) {
        byte[] payload = reportingDashboardExportService.exportPdf(section, filters);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(reportingDashboardExportService.buildFilename(section, "pdf", filters))
                                .build()
                                .toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(payload);
    }
}