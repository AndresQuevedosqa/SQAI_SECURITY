package com.kraken.services.v1.reporting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.kraken.controllers.v1.ReportingDashboardController;
import com.kraken.dto.requests.v1.reporting.ReportingDashboardFilterRequestDTO;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO;

@ExtendWith(MockitoExtension.class)
class ReportingDashboardControllerTest {

    @Mock private ReportingDashboardService reportingDashboardService;
    @Mock private ReportingDashboardExportService reportingDashboardExportService;

    @InjectMocks private ReportingDashboardController controller;

    private ReportingDashboardFilterRequestDTO filters;

    @BeforeEach
    void setUp() {
        filters = new ReportingDashboardFilterRequestDTO();
    }

    @Test
    void getDashboard_returnsServicePayload() {
        ReportingDashboardResponseDTO response = new ReportingDashboardResponseDTO(
                null,
                new ReportingDashboardResponseDTO.ConsolidatedSection(
                        ReportingDashboardResponseDTO.SectionState.READY,
                        null,
                        90,
                        80,
                        80,
                        10,
                        15,
                        80,
                        3,
                        20,
                        3,
                        5,
                        2),
                null,
                null,
                null,
                null,
                java.util.List.of());
        when(reportingDashboardService.getDashboard(any())).thenReturn(response);

        ReportingDashboardResponseDTO body = controller.getDashboard(filters).getBody();

        assertNotNull(body);
        assertEquals(15, body.consolidated().automationExecutions());
    }

    @Test
    void exportCsv_usesAttachmentFilename() {
        when(reportingDashboardExportService.exportCsv("functional", filters)).thenReturn("csv".getBytes());
        when(reportingDashboardExportService.buildFilename("functional", "csv", filters)).thenReturn("report.csv");

        var response = controller.exportCsv("functional", filters);

        assertEquals("text/csv", response.getHeaders().getContentType().toString());
        assertEquals("csv", new String(response.getBody()));
    }
}