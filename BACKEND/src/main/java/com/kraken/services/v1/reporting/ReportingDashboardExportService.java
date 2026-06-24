package com.kraken.services.v1.reporting;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.kraken.dto.requests.v1.reporting.ReportingDashboardFilterRequestDTO;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReportingDashboardExportService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT);
    private static final String REPORT_BRAND_LABEL = "sq-ai. Reporting Dashboard";
    private static final Color TITLE_COLOR = parseHexColor("#0387d", new Color(0x00, 0x38, 0x7D));
    private static final Color SUBTITLE_COLOR = parseHexColor("#0032a7", new Color(0x00, 0x32, 0xA7));

    private final ReportingDashboardService reportingDashboardService;
    private final ReportingDashboardAccessService accessService;

    public byte[] exportCsv(String section, ReportingDashboardFilterRequestDTO filters) {
        String normalizedSection = normalizeSection(section);
        ReportingDashboardAccessService.ReportingAccessContext context = accessService.resolve(filters);

        if (!accessService.canExportCsv(context)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sin permiso para exportar dashboard en CSV");
        }
        ensureSectionExportAllowed(context, normalizedSection);

        ReportingDashboardResponseDTO response = reportingDashboardService.getDashboard(filters);
        List<String> lines = new ArrayList<>();

        switch (normalizedSection) {
            case "functional" -> {
                lines.add("organización," + escape(response.filters().organizationName() != null ? response.filters().organizationName() : response.filters().organizationId()));
                lines.add("proyecto," + escape(resolveProjectLabel(response)));
                lines.add("");
                lines.add("métrica,porcentaje");
                lines.add("efectividad," + response.functional().effectiveness().percentage());
                lines.add("cobertura," + response.functional().coverage().percentage());
                lines.add("");
                lines.add("actividad_reciente,creador,detalles,fecha,estado");
                response.functional().recentActivity().forEach(item ->
                        lines.add(String.join(",",
                                escape(item.id()),
                                escape(item.label()),
                                escape(item.detail()),
                                escape(item.occurredAt() != null ? DATE_FORMAT.format(item.occurredAt()) : ""),
                                escape(item.status()))));
            }
            case "automation" -> {
                lines.add("organización," + escape(response.filters().organizationName() != null ? response.filters().organizationName() : response.filters().organizationId()));
                lines.add("proyecto," + escape(resolveProjectLabel(response)));
                lines.add("total_scripts," + response.automation().totalScripts());
                lines.add("total_ejecuciones," + response.automation().totalExecutions());
                lines.add("ejecuciones_éxitosas," + response.automation().successfulExecutions());
                lines.add("ejecuciones_fallidas," + response.automation().failedExecutions());
                lines.add("porcentaje_éxitosas," + response.automation().successfulPercentage() + "%");
                lines.add("porcentaje_fallidas," + response.automation().failedPercentage() + "%");
                lines.add("tasa_exito," + pct(response.automation().successfulExecutions(), response.automation().totalExecutions()) + "%");
                lines.add("");
                lines.add("período,total_ejecuciones,ejecuciones_éxitosas,ejecuciones_fallidas");
                response.automation().history().forEach(bucket ->
                        lines.add(String.join(",",
                                escape(bucket.bucket()),
                                String.valueOf(bucket.totalExecutions()),
                                String.valueOf(bucket.successfulExecutions()),
                                String.valueOf(bucket.failedExecutions()))));
                lines.add("");
                lines.add("actividad_reciente,automatización,detalle,fecha,estado");
                response.automation().recentActivity().forEach(item ->
                        lines.add(String.join(",",
                                escape(item.id()),
                                escape(item.label()),
                                escape(item.detail()),
                                escape(item.occurredAt() != null ? DATE_FORMAT.format(item.occurredAt()) : ""),
                                escape(item.status()))));
            }
            case "performance" -> {
                lines.add("organización," + escape(response.filters().organizationName() != null ? response.filters().organizationName() : response.filters().organizationId()));
                lines.add("proyecto," + escape(resolveProjectLabel(response)));
                lines.add("fecha_generado," + (response.performance().generatedAt() != null ? DATE_FORMAT.format(response.performance().generatedAt()) : "N/A"));
                lines.add("total_scripts," + response.performance().totalScripts());
                lines.add("scripts_postman," + response.performance().postmanScripts());
                lines.add("scripts_swagger," + response.performance().swaggerScripts());
                lines.add("scripts_api," + response.performance().apiScripts());
                if (response.performance().totalScripts() > 0) {
                    lines.add("porcentaje_postman," + pct(response.performance().postmanScripts(), response.performance().totalScripts()) + "%");
                    lines.add("porcentaje_swagger," + pct(response.performance().swaggerScripts(), response.performance().totalScripts()) + "%");
                    lines.add("porcentaje_api," + pct(response.performance().apiScripts(), response.performance().totalScripts()) + "%");
                }
                lines.add("");
                lines.add("ejecución,etiqueta,ejecutado_en,estado,tiempo_respuesta_ms,errores_totales");
                response.performance().recentReports().forEach(report ->
                        lines.add(String.join(",",
                                escape(report.executionId()),
                                escape(report.label()),
                                escape(report.executedAt() != null ? DATE_FORMAT.format(report.executedAt()) : ""),
                                escape(report.status()),
                                String.valueOf(report.avgResponseTimeMs()),
                                String.valueOf(report.totalErrors()))));
            }
            case "security" -> {
                lines.add("organización," + escape(response.filters().organizationName() != null ? response.filters().organizationName() : response.filters().organizationId()));
                lines.add("proyecto," + escape(resolveProjectLabel(response)));
                lines.add("");
                lines.add("id_elemento,nombre,nivel,estado,puntuación,clasificación");
                response.security().prioritizedItems().forEach(item ->
                        lines.add(String.join(",",
                                String.valueOf(item.riskItemId()),
                                escape(item.name()),
                                escape(item.level()),
                                escape(item.status()),
                                String.valueOf(item.score()),
                                escape(item.classification()))));
            }
            default -> {
                lines.add("organización," + escape(response.filters().organizationName() != null ? response.filters().organizationName() : response.filters().organizationId()));
                lines.add("proyecto," + escape(resolveProjectLabel(response)));
                lines.add("");
                lines.add("sección,valor");
                if (accessService.canAccessSection(context, "functional")) {
                    lines.add("efectividad_funcional," + response.consolidated().functionalEffectiveness());
                    lines.add("cobertura_funcional," + response.consolidated().functionalCoverage());
                }
                if (accessService.canAccessSection(context, "automation")) {
                    lines.add("total_scripts_automatización," + response.consolidated().automationTotalScripts());
                    lines.add("ejecuciones_automatización," + response.consolidated().automationExecutions());
                    lines.add("tasa_éxito_automatización," + response.consolidated().automationSuccessRate());
                    lines.add("ejecuciones_fallidas_automatización," + response.consolidated().automationFailedExecutions());
                    lines.add("tasa_fallo_automatización," + response.consolidated().automationFailedRate());
                }
                if (accessService.canAccessSection(context, "performance")) {
                    lines.add("reportes_performance," + response.consolidated().performanceReports());
                }
                if (accessService.canAccessSection(context, "security")) {
                    lines.add("vulnerabilidades_seguridad," + response.consolidated().securityVulnerabilities());
                    lines.add("vulnerabilidades_críticas_abiertas," + response.consolidated().securityCriticalOpen());
                }
            }
        }

        String csvContent = String.join(System.lineSeparator(), lines);
        return ("\uFEFF" + csvContent).getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportPdf(String section, ReportingDashboardFilterRequestDTO filters) {
        String normalizedSection = normalizeSection(section);
        ReportingDashboardAccessService.ReportingAccessContext context = accessService.resolve(filters);

        if (!accessService.canExportPdf(context)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sin permiso para exportar dashboard en PDF");
        }
        ensureSectionExportAllowed(context, normalizedSection);

        ReportingDashboardResponseDTO response = reportingDashboardService.getDashboard(filters);
        List<PdfLine> lines = buildPdfLines(normalizedSection, response, context);

        try (PDDocument document = new PDDocument(); ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                drawBrandHeaderFooter(contentStream, page);

                float y = 770;
                for (PdfLine line : lines) {
                    if (line.type() == PdfLineType.SPACER) {
                        y -= 8;
                        continue;
                    }

                    if (y < 50) {
                        break;
                    }

                    float fontSize = switch (line.type()) {
                        case TITLE -> 17f;
                        case SUBTITLE -> 13f;
                        default -> 11f;
                    };

                    PDType1Font font = switch (line.type()) {
                        case TITLE, SUBTITLE -> PDType1Font.HELVETICA_BOLD;
                        default -> PDType1Font.HELVETICA;
                    };

                    Color color = switch (line.type()) {
                        case TITLE -> TITLE_COLOR;
                        case SUBTITLE -> SUBTITLE_COLOR;
                        default -> Color.BLACK;
                    };

                    contentStream.beginText();
                    contentStream.setFont(font, fontSize);
                    contentStream.setNonStrokingColor(color);
                    contentStream.newLineAtOffset(40, y);
                    contentStream.showText(sanitizePdfText(line.text()));
                    contentStream.endText();

                    y -= line.type() == PdfLineType.TITLE ? 24 : 16;
                }
            }

            document.save(outputStream);
            return outputStream.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo generar PDF", ex);
        }
    }

    public String buildFilename(String section, String extension, ReportingDashboardFilterRequestDTO filters) {
        String normalizedSection = normalizeSection(section);
        String displaySection = normalizedSection.equals("consolidated") ? "consolidado" : normalizedSection;
        String from = filters.getDateFrom() != null ? filters.getDateFrom().toString() : "mes-actual";
        String to = filters.getDateTo() != null ? filters.getDateTo().toString() : "mes-actual";
        return "reporte-dashboard-" + displaySection + "-" + from + "-" + to + "." + extension;
    }

        private List<PdfLine> buildPdfLines(String section,
            ReportingDashboardResponseDTO response,
            ReportingDashboardAccessService.ReportingAccessContext context) {
        List<PdfLine> lines = new ArrayList<>();
        String displaySection = section.equals("consolidated") ? "Consolidado" : section.substring(0, 1).toUpperCase(Locale.ROOT) + section.substring(1);
        lines.add(new PdfLine(PdfLineType.TITLE, "Reporte Dashboard - " + displaySection));
        lines.add(new PdfLine(PdfLineType.SUBTITLE, "Organización: " + (response.filters().organizationName() != null ? response.filters().organizationName() : response.filters().organizationId())));
        lines.add(new PdfLine(PdfLineType.SUBTITLE, "Proyecto: " + resolveProjectLabel(response)));
        lines.add(new PdfLine(PdfLineType.SPACER, ""));

        switch (section) {
            case "functional" -> {
                lines.add(new PdfLine(PdfLineType.BODY, "Efectividad: " + response.functional().effectiveness().percentage() + "%"));
                lines.add(new PdfLine(PdfLineType.BODY, "Cobertura: " + response.functional().coverage().percentage() + "%"));
                lines.add(new PdfLine(PdfLineType.SPACER, ""));
                lines.add(new PdfLine(PdfLineType.SUBTITLE, "Actividad Reciente:"));
                response.functional().recentActivity().forEach(item ->
                        lines.add(new PdfLine(PdfLineType.BODY, "  - " + item.label() + " (" + item.status() + ")")));
            }
            case "automation" -> {
                lines.add(new PdfLine(PdfLineType.BODY, "Scripts: " + response.automation().totalScripts()));
                lines.add(new PdfLine(PdfLineType.BODY, "Ejecuciones: " + response.automation().totalExecutions()));
                lines.add(new PdfLine(PdfLineType.BODY, "Exitosas: " + response.automation().successfulExecutions() + " (" + response.automation().successfulPercentage() + "%)"));
                lines.add(new PdfLine(PdfLineType.BODY, "Fallidas: " + response.automation().failedExecutions() + " (" + response.automation().failedPercentage() + "%)"));
                lines.add(new PdfLine(PdfLineType.BODY, "Tasa exito: " + pct(response.automation().successfulExecutions(), response.automation().totalExecutions()) + "%"));
                lines.add(new PdfLine(PdfLineType.SPACER, ""));
                lines.add(new PdfLine(PdfLineType.SUBTITLE, "Actividad Reciente:"));
                response.automation().recentActivity().forEach(item ->
                        lines.add(new PdfLine(PdfLineType.BODY, "  - " + item.label() + " (" + normalizeAutomationStatusForPdf(item.status()) + ")")));
            }
            case "performance" -> {
                lines.add(new PdfLine(PdfLineType.BODY, "Fecha generado: " + (response.performance().generatedAt() != null ? DATE_FORMAT.format(response.performance().generatedAt()) : "N/A")));
                lines.add(new PdfLine(PdfLineType.BODY, "Scripts creados: " + response.performance().totalScripts()));
                lines.add(new PdfLine(PdfLineType.BODY, "Scripts Postman: " + response.performance().postmanScripts()));
                lines.add(new PdfLine(PdfLineType.BODY, "Scripts Swagger: " + response.performance().swaggerScripts()));
                lines.add(new PdfLine(PdfLineType.BODY, "Scripts API: " + response.performance().apiScripts()));
                if (response.performance().totalScripts() > 0) {
                    lines.add(new PdfLine(PdfLineType.BODY, "% Postman: " + pct(response.performance().postmanScripts(), response.performance().totalScripts()) + "%"));
                    lines.add(new PdfLine(PdfLineType.BODY, "% Swagger: " + pct(response.performance().swaggerScripts(), response.performance().totalScripts()) + "%"));
                    lines.add(new PdfLine(PdfLineType.BODY, "% API: " + pct(response.performance().apiScripts(), response.performance().totalScripts()) + "%"));
                }
                lines.add(new PdfLine(PdfLineType.BODY, "Reportes: " + response.performance().totalReports()));
                lines.add(new PdfLine(PdfLineType.BODY, "Tiempo medio: " + response.performance().averageResponseTimeMs()));
                lines.add(new PdfLine(PdfLineType.SPACER, ""));
                lines.add(new PdfLine(PdfLineType.SUBTITLE, "Actividad Reciente:"));
                lines.add(new PdfLine(PdfLineType.BODY, "ejecución,etiqueta,ejecutado_en,estado,tiempo_respuesta_ms,errores_totales"));
                response.performance().recentReports().forEach(report ->
                    lines.add(new PdfLine(PdfLineType.BODY, String.join(",",
                        report.executionId() != null ? report.executionId() : "",
                        escape(report.label()),
                        report.executedAt() != null ? DATE_FORMAT.format(report.executedAt()) : "",
                        normalizePerformanceStatusForPdf(report.status()),
                        String.valueOf(report.avgResponseTimeMs() != null ? report.avgResponseTimeMs() : 0),
                        String.valueOf(report.totalErrors() != null ? report.totalErrors() : 0)))));
            }
            case "security" -> {
                lines.add(new PdfLine(PdfLineType.BODY, "Vulnerabilidades: " + response.security().totalVulnerabilities()));
                lines.add(new PdfLine(PdfLineType.BODY, "Críticas abiertas: " + response.security().criticalOpen()));
                lines.add(new PdfLine(PdfLineType.BODY, "Clasificación: " + response.security().classification()));
            }
            default -> {
                if (accessService.canAccessSection(context, "functional")) {
                    lines.add(new PdfLine(PdfLineType.BODY, "Efectividad Funcional: " + response.consolidated().functionalEffectiveness() + "%"));
                    lines.add(new PdfLine(PdfLineType.BODY, "Cobertura Funcional: " + response.consolidated().functionalCoverage() + "%"));
                }
                if (accessService.canAccessSection(context, "automation")) {
                    lines.add(new PdfLine(PdfLineType.BODY, "Total Scripts Automatización: " + response.consolidated().automationTotalScripts()));
                    lines.add(new PdfLine(PdfLineType.BODY, "Ejecuciones Automatización: " + response.consolidated().automationExecutions()));
                    lines.add(new PdfLine(PdfLineType.BODY, "Tasa Éxito Automatización: " + response.consolidated().automationSuccessRate() + "%"));
                    lines.add(new PdfLine(PdfLineType.BODY, "Ejecuciones Fallidas Automatización: " + response.consolidated().automationFailedExecutions()));
                    lines.add(new PdfLine(PdfLineType.BODY, "Tasa Fallo Automatización: " + response.consolidated().automationFailedRate() + "%"));
                }
                if (accessService.canAccessSection(context, "performance")) {
                    lines.add(new PdfLine(PdfLineType.BODY, "Reportes Performance: " + response.consolidated().performanceReports()));
                }
                if (accessService.canAccessSection(context, "security")) {
                    lines.add(new PdfLine(PdfLineType.BODY, "Vulnerabilidades: " + response.consolidated().securityVulnerabilities()));
                    lines.add(new PdfLine(PdfLineType.BODY, "Vulnerabilidades Críticas Abiertas: " + response.consolidated().securityCriticalOpen()));
                }
            }
        }

        return lines;
    }

    private void drawBrandHeaderFooter(PDPageContentStream contentStream, PDPage page) throws IOException {
        contentStream.beginText();
        contentStream.setFont(PDType1Font.HELVETICA_BOLD, 10);
        contentStream.setNonStrokingColor(TITLE_COLOR);
        contentStream.newLineAtOffset(40, page.getMediaBox().getHeight() - 24);
        contentStream.showText(REPORT_BRAND_LABEL);
        contentStream.endText();

        float footerFontSize = 9f;
        float textWidth = PDType1Font.HELVETICA.getStringWidth(REPORT_BRAND_LABEL) / 1000 * footerFontSize;
        float x = (page.getMediaBox().getWidth() - textWidth) / 2;

        contentStream.beginText();
        contentStream.setFont(PDType1Font.HELVETICA, footerFontSize);
        contentStream.setNonStrokingColor(SUBTITLE_COLOR);
        contentStream.newLineAtOffset(x, 20);
        contentStream.showText(REPORT_BRAND_LABEL);
        contentStream.endText();
    }

    private String sanitizePdfText(String input) {
        return input == null ? "" : input.replace('\t', ' ');
    }

    private static Color parseHexColor(String hex, Color fallback) {
        if (hex == null) {
            return fallback;
        }

        String normalized = hex.trim().replace("#", "");
        if (normalized.length() == 3) {
            normalized = "" + normalized.charAt(0) + normalized.charAt(0)
                    + normalized.charAt(1) + normalized.charAt(1)
                    + normalized.charAt(2) + normalized.charAt(2);
        }

        if (normalized.length() != 6) {
            return fallback;
        }

        try {
            return new Color(Integer.parseInt(normalized, 16));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private enum PdfLineType {
        TITLE,
        SUBTITLE,
        BODY,
        SPACER
    }

    private record PdfLine(PdfLineType type, String text) {
    }

    private String toMetricLine(String metric, ReportingDashboardResponseDTO.MetricBreakdown breakdown) {
        return String.join(",",
                escape(metric),
                String.valueOf(breakdown.numerator()),
                String.valueOf(breakdown.denominator()),
                String.valueOf(breakdown.percentage()));
    }

    private String normalizeSection(String section) {
        if (section == null || section.isBlank()) {
            return "consolidated";
        }
        return section.trim().toLowerCase(Locale.ROOT);
    }

    private void ensureSectionExportAllowed(ReportingDashboardAccessService.ReportingAccessContext context, String section) {
        if ("consolidated".equals(section)) {
            boolean hasSomeSectionAccess = accessService.canAccessSection(context, "functional")
                    || accessService.canAccessSection(context, "automation")
                    || accessService.canAccessSection(context, "performance")
                    || accessService.canAccessSection(context, "security");
            if (!hasSomeSectionAccess) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Sin permisos para exportar apartados del dashboard");
            }
            return;
        }

        if (!accessService.canAccessSection(context, section)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Sin permiso para exportar el apartado " + section);
        }
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    private String resolveProjectLabel(ReportingDashboardResponseDTO response) {
        return response.filters().projectName() != null ? response.filters().projectName() : "Todos";
    }

    private double pct(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0;
        }
        return Math.round(((double) numerator / denominator) * 10000.0) / 100.0;
    }

    private String normalizeAutomationStatusForPdf(String status) {
        if (status == null) {
            return "Fallido";
        }
        String normalized = status.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("ejec") || normalized.contains("running")) {
            return "Fallido";
        }
        return status;
    }

    private String normalizePerformanceStatusForPdf(String status) {
        if (status == null) {
            return "PENDIENTE";
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "COMPLETED", "COMPLETADO", "COMPLETADA", "SUCCESS", "SUCCEEDED", "PASSED" -> "COMPLETADA";
            case "FAILED", "ERROR", "CANCELED", "CANCELLED" -> "FALLIDA";
            default -> normalized;
        };
    }
}