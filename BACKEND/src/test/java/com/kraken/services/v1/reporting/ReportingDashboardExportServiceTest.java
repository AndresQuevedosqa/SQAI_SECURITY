package com.kraken.services.v1.reporting;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import com.kraken.dto.requests.v1.reporting.ReportingDashboardFilterRequestDTO;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO;

@ExtendWith(MockitoExtension.class)
class ReportingDashboardExportServiceTest {

    @Mock
    private ReportingDashboardService reportingDashboardService;

    @Mock
    private ReportingDashboardAccessService accessService;

    @InjectMocks
    private ReportingDashboardExportService exportService;

    private ReportingDashboardFilterRequestDTO filters;

    @BeforeEach
    void setUp() {
        filters = new ReportingDashboardFilterRequestDTO();
    }

    @Test
    void exportCsv_forbiddenWhenUserHasNoCsvPermission() {
        ReportingDashboardAccessService.ReportingAccessContext context = buildContext();
        when(accessService.resolve(filters)).thenReturn(context);
        when(accessService.canExportCsv(context)).thenReturn(false);

        assertThrows(ResponseStatusException.class, () -> exportService.exportCsv("consolidated", filters));
    }

    @Test
    void exportCsv_consolidatedIncludesOnlyAuthorizedSections() {
        ReportingDashboardAccessService.ReportingAccessContext context = buildContext();
        when(accessService.resolve(filters)).thenReturn(context);
        when(accessService.canExportCsv(context)).thenReturn(true);
        when(accessService.canAccessSection(context, "functional")).thenReturn(true);
        when(accessService.canAccessSection(context, "automation")).thenReturn(false);
        when(accessService.canAccessSection(context, "performance")).thenReturn(false);
        when(accessService.canAccessSection(context, "security")).thenReturn(false);

        when(reportingDashboardService.getDashboard(filters)).thenReturn(buildDashboardResponse());

        byte[] payload = exportService.exportCsv("consolidated", filters);
        String csv = new String(payload, StandardCharsets.UTF_8);

        assertTrue(csv.contains("efectividad_funcional"));
        assertFalse(csv.contains("reportes_performance"));
        assertFalse(csv.contains("vulnerabilidades_seguridad"));
    }

    private ReportingDashboardAccessService.ReportingAccessContext buildContext() {
        return new ReportingDashboardAccessService.ReportingAccessContext(
                null,
                "org-1",
                "Org",
                false,
                Set.of(),
                List.of("app-1"),
                "Proyecto",
                LocalDateTime.now().minusDays(7),
                LocalDateTime.now(),
                null,
                null);
    }

    private ReportingDashboardResponseDTO buildDashboardResponse() {
        return new ReportingDashboardResponseDTO(
                new ReportingDashboardResponseDTO.AppliedFilters(
                        "org-1",
                        "Org",
                        "app-1",
                        "Proyecto",
                        LocalDateTime.now().minusDays(7),
                        LocalDateTime.now(),
                        null,
                        null),
                new ReportingDashboardResponseDTO.ConsolidatedSection(
                        ReportingDashboardResponseDTO.SectionState.READY,
                        null,
                        90,
                        80,
                        70,
                        10,
                        20,
                        75,
                        5,
                        25,
                        8,
                        6,
                        2),
                null,
                null,
                null,
                null,
                List.of());
    }
}
