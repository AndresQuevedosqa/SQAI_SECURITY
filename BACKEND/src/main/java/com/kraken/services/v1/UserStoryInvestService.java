package com.kraken.services.v1;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.requests.v1.RefinementApproveRequestDTO;
import com.kraken.dto.requests.v1.RefinementExportRequestDTO;
import com.kraken.dto.responses.v1.RefinementApprovedCaseResponseDTO;
import com.kraken.dto.responses.v1.RefinementExportDocumentDTO;
import com.kraken.dto.requests.v1.UserStoryInvestRequestDTO;
import com.kraken.dto.responses.v1.UserStoryInvestResponseDTO;
import com.kraken.models.RefinementApprovedCase;
import com.kraken.repositories.RefinementApprovedCaseRepository;
import com.kraken.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserStoryInvestService implements UserStoryInvestServiceInterface {
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final RefinementApprovedCaseRepository refinementApprovedCaseRepository;
    private final UserRepository userRepository;

    @Value("${invest.webhook.dev}")
    private String investWebhookDev;
    @Value("${invest.webhook.qa}")
    private String investWebhookQa;
    @Value("${invest.webhook.env:dev}")
    private String investWebhookEnv;
    @Value("${invest.webhook.api-key}")
    private String investWebhookApiKey;
    @Value("${invest.webhook.api-key-header-name:X-API-KEY}")
    private String investWebhookApiKeyHeaderName;

    @Override
    public UserStoryInvestResponseDTO validateInvest(UserStoryInvestRequestDTO request) {
        String url = "dev".equalsIgnoreCase(investWebhookEnv) ? investWebhookDev : investWebhookQa;
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + investWebhookApiKey);
        headers.set(investWebhookApiKeyHeaderName, investWebhookApiKey);
        String originalUserStory = sanitize(request.getUserInput());
        String body;
        try {
            body = objectMapper.writeValueAsString(Map.of("user_input", originalUserStory));
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No fue posible construir la solicitud INVEST", ex);
        }
        HttpEntity<String> entity = new HttpEntity<>(body, headers);
        ResponseEntity<String> response;
        try {
            response = restTemplate.postForEntity(url, entity, String.class);
        } catch (HttpStatusCodeException ex) {
            UserStoryInvestResponseDTO errorResponse = tryParseInvestErrorResponse(ex, originalUserStory);
            if (errorResponse != null) {
                return errorResponse;
            }

            throw new ResponseStatusException(
                    ex.getStatusCode(),
                    "Error en el validador INVEST: " + ex.getStatusText(),
                    ex);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Error al conectar con el validador INVEST", ex);
        }
        if (response.getStatusCode().is2xxSuccessful()) {
            try {
                JsonNode root = objectMapper.readTree(response.getBody());
                return parseInvestResponse(root, response.getStatusCode().value(), originalUserStory);
            } catch (Exception e) {
                return buildFallbackResponse(response.getStatusCode().value(), response.getBody(), originalUserStory);
            }
        } else {
            throw new ResponseStatusException(response.getStatusCode(), "Error en la validación INVEST");
        }
    }

    @Override
    public RefinementApprovedCaseResponseDTO approveRefinementCase(RefinementApproveRequestDTO request,
                                                                   String userId,
                                                                   String orgId) {
        String refinedFromSummary = request.getValidationSummary() == null
                ? null
                : request.getValidationSummary().getRefinedUserStory();
        boolean hasRefinedStory = (request.getRefinedUserStory() != null && !request.getRefinedUserStory().isBlank())
            || (refinedFromSummary != null && !refinedFromSummary.isBlank());
        String approvedStory = firstNonBlank(request.getRefinedUserStory(),
                refinedFromSummary,
                request.getUserInput());
        if (approvedStory == null) {
            approvedStory = "";
        }

        List<RefinementApproveRequestDTO.ValidationItem> passedItems;
        List<RefinementApproveRequestDTO.ValidationItem> failedItems;
        boolean success;
        int responseCode;
        int totalValidations;
        int totalPassed;
        int totalFailed;
        java.math.BigDecimal passRate;

        if (hasRefinedStory) {
            // Regla de negocio: si ya viene refinada, aprobar directamente.
            passedItems = request.getPassed() == null ? new ArrayList<>() : new ArrayList<>(request.getPassed());
            failedItems = List.of();

            totalPassed = request.getValidationSummary() != null && request.getValidationSummary().getTotalPassed() != null
                ? Math.max(request.getValidationSummary().getTotalPassed(), passedItems.size())
                : passedItems.size();
            totalValidations = request.getValidationSummary() != null && request.getValidationSummary().getTotalValidations() != null
                ? Math.max(request.getValidationSummary().getTotalValidations(), totalPassed)
                : totalPassed;
            totalFailed = 0;
            passRate = java.math.BigDecimal.valueOf(100);
            success = true;
            responseCode = 200;
        } else {
            // Si no viene refinada, validar la historia final elegida.
            UserStoryInvestResponseDTO validationResult = validateInvest(new UserStoryInvestRequestDTO(approvedStory));

            if (!isCaseApprovable(validationResult)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Solo se pueden aprobar casos que hayan pasado todas las validaciones");
            }

            passedItems = toApprovalItems(validationResult.getPassed());
            failedItems = toApprovalItems(validationResult.getFailed());
            success = validationResult.isSuccess();
            responseCode = validationResult.getCode();
            totalValidations = validationResult.getValidationSummary().getTotalValidations();
            totalPassed = validationResult.getValidationSummary().getTotalPassed();
            totalFailed = validationResult.getValidationSummary().getTotalFailed();
            passRate = java.math.BigDecimal.valueOf(validationResult.getValidationSummary().getPassRate());
        }

        RefinementApprovedCase entity = RefinementApprovedCase.builder()
                .organizationId(orgId)
                .approved(true)
                .approvedBy(userId)
            .success(success)
            .responseCode(responseCode)
            .totalValidations(totalValidations)
            .totalPassed(totalPassed)
            .totalFailed(totalFailed)
            .passRate(passRate)
                // Persistimos la historia final aprobada para evitar devolver la original cuando ya fue refinada.
                .userInput(approvedStory)
                .refinedUserStory(approvedStory)
            .passedJson(toJson(passedItems))
            .failedJson(toJson(failedItems))
                .build();

        RefinementApprovedCase saved = refinementApprovedCaseRepository.save(entity);
        return toResponse(saved);
    }

    @Override
    public RefinementExportDocumentDTO exportApprovedRefinementCases(RefinementExportRequestDTO request,
                                                                      String userId,
                                                                      String orgId) {
        List<Long> ids = request.getIds();
        String format = normalizeExportFormat(request.getFormat());
        List<RefinementApprovedCase> cases = refinementApprovedCaseRepository.findByIdInAndOrganizationId(ids, orgId);

        Set<Long> foundIds = cases.stream().map(RefinementApprovedCase::getId).collect(Collectors.toSet());
        List<Long> missingIds = ids.stream().filter(id -> !foundIds.contains(id)).toList();
        if (!missingIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No se encontraron casos aprobados para los ids: " + missingIds);
        }

        List<Long> exportedIds = new ArrayList<>();

        for (RefinementApprovedCase c : cases) {
            if (!c.isApproved()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "El caso " + c.getId() + " no esta aprobado y no puede exportarse");
            }
            if (!c.isExported()) {
                c.setExported(true);
                c.setExportedBy(userId);
                c.setExportedAt(LocalDateTime.now());
                exportedIds.add(c.getId());
            }
        }

        refinementApprovedCaseRepository.saveAll(cases);

        List<RefinementApprovedCase> orderedCases = new ArrayList<>(cases);
        orderedCases.sort(Comparator.comparing(RefinementApprovedCase::getApprovedAt).reversed());

        byte[] content = buildExportContent(orderedCases, format);
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        String fileName = "HU refinada aprobada -" + timestamp + "." + format;

        return RefinementExportDocumentDTO.builder()
                .content(content)
                .fileName(fileName)
                .contentType(resolveContentType(format))
                .exportedCount(exportedIds.size())
                .build();
    }

    private String normalizeExportFormat(String format) {
        // Default a "pdf" si es null o vacío
        if (format == null || format.trim().isEmpty()) {
            return "pdf";
        }
        String normalized = format.trim().toLowerCase();
        if (!List.of("pdf", "docx", "doc").contains(normalized)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Formato de exportacion no valido. Use: pdf, docx o doc");
        }
        return normalized;
    }

    private byte[] buildExportContent(List<RefinementApprovedCase> cases, String format) {
        return switch (format) {
            case "pdf" -> buildPdfContent(cases);
            case "docx" -> buildDocxContent(cases);
            case "doc" -> buildDocContent(cases);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Formato de exportacion no valido. Use: pdf, docx o doc");
        };
    }

    private String resolveContentType(String format) {
        return switch (format) {
            case "pdf" -> "application/pdf";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "doc" -> "application/msword";
            default -> MediaType.APPLICATION_OCTET_STREAM_VALUE;
        };
    }

    private String buildReportText(List<RefinementApprovedCase> cases) {
        StringBuilder sb = new StringBuilder();
        sb.append("REPORTE DE CASOS APROBADOS DE REFINAMIENTO\n");
        sb.append("=".repeat(70)).append("\n\n");
        sb.append("Total de casos: ").append(cases.size()).append("\n\n");

        for (RefinementApprovedCase c : cases) {
            sb.append("\nCASO ID: ").append(c.getId()).append("\n");
            sb.append("-".repeat(70)).append("\n");
            sb.append("Aprobado en: ").append(formatDate(c.getApprovedAt())).append("\n");
            sb.append("Aprobado por: ").append(resolveUsername(c.getApprovedBy())).append("\n");
            sb.append("Tasa de aprobacion: ").append(c.getPassRate() == null ? "0%" : c.getPassRate() + "%").append("\n");
            sb.append("Total de validaciones: ").append(c.getTotalValidations()).append("\n");
            sb.append("Validaciones aprobadas: ").append(c.getTotalPassed()).append("\n\n");
            
            sb.append("HISTORIA ORIGINAL:\n");
            sb.append(c.getUserInput() == null ? "(Sin contenido)" : c.getUserInput()).append("\n\n");
            
            sb.append("HISTORIA REFINADA:\n");
            sb.append(c.getRefinedUserStory() == null ? "(Sin contenido)" : c.getRefinedUserStory()).append("\n\n");
            
            sb.append("VALIDACIONES CUMPLIDAS:\n");
            List<RefinementApproveRequestDTO.ValidationItem> validations = parseValidationItems(c.getPassedJson());
            if (validations.isEmpty()) {
                sb.append("(Sin validaciones registradas)\n");
            } else {
                for (RefinementApproveRequestDTO.ValidationItem item : validations) {
                    sb.append("• ").append(toSpanishValidationName(item.getValidationName())).append(": ");
                    sb.append(toSpanishValidationMessage(item)).append("\n");
                }
            }
            
            sb.append("\n").append("=".repeat(70)).append("\n");
        }
        return sb.toString();
    }

    private byte[] buildPdfContent(List<RefinementApprovedCase> cases) {
        String report = buildReportText(cases);
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);

            PDPageContentStream contentStream = new PDPageContentStream(document, page);
            contentStream.setFont(PDType1Font.HELVETICA, 10);
            contentStream.beginText();
            contentStream.newLineAtOffset(40, 760);

            int lineCount = 0;
            for (String line : report.split("\\r?\\n")) {
                if (lineCount >= 48) {
                    contentStream.endText();
                    contentStream.close();
                    page = new PDPage();
                    document.addPage(page);
                    contentStream = new PDPageContentStream(document, page);
                    contentStream.setFont(PDType1Font.HELVETICA, 10);
                    contentStream.beginText();
                    contentStream.newLineAtOffset(40, 760);
                    lineCount = 0;
                }
                String limitedLine = line.length() > 110 ? line.substring(0, 110) : line;
                contentStream.showText(toPdfSafeText(limitedLine));
                contentStream.newLineAtOffset(0, -15);
                lineCount++;
            }

            contentStream.endText();
            contentStream.close();
            document.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No fue posible generar el archivo PDF", ex);
        }
    }

    private byte[] buildDocxContent(List<RefinementApprovedCase> cases) {
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph title = document.createParagraph();
            XWPFRun titleRun = title.createRun();
            titleRun.setBold(true);
            titleRun.setFontSize(14);
            titleRun.setText("REPORTE DE CASOS APROBADOS DE REFINAMIENTO");

            XWPFParagraph total = document.createParagraph();
            total.createRun().setText("Total de casos: " + cases.size());

            for (RefinementApprovedCase c : cases) {
                XWPFParagraph spacer = document.createParagraph();
                spacer.createRun().setText("");

                XWPFParagraph caseId = document.createParagraph();
                XWPFRun caseIdRun = caseId.createRun();
                caseIdRun.setBold(true);
                caseIdRun.setFontSize(12);
                caseIdRun.setText("CASO ID: " + c.getId());

                XWPFParagraph p = document.createParagraph();
                XWPFRun r = p.createRun();
                r.setText("Aprobado en: " + formatDate(c.getApprovedAt()));
                r.addBreak();
                r.setText("Aprobado por: " + resolveUsername(c.getApprovedBy()));
                r.addBreak();
                r.setText("Tasa de aprobacion: " + (c.getPassRate() == null ? "0%" : c.getPassRate() + "%"));
                r.addBreak();
                r.setText("Total de validaciones: " + c.getTotalValidations());
                r.addBreak();
                r.setText("Validaciones aprobadas: " + c.getTotalPassed());
                r.addBreak();
                r.addBreak();
                
                XWPFParagraph origTitle = document.createParagraph();
                XWPFRun origTitleRun = origTitle.createRun();
                origTitleRun.setBold(true);
                origTitleRun.setText("HISTORIA ORIGINAL:");
                
                XWPFParagraph origContent = document.createParagraph();
                origContent.createRun().setText(c.getUserInput() == null ? "(Sin contenido)" : c.getUserInput());
                
                XWPFParagraph refTitle = document.createParagraph();
                XWPFRun refTitleRun = refTitle.createRun();
                refTitleRun.setBold(true);
                refTitleRun.setText("HISTORIA REFINADA:");
                
                XWPFParagraph refContent = document.createParagraph();
                refContent.createRun().setText(c.getRefinedUserStory() == null ? "(Sin contenido)" : c.getRefinedUserStory());
                
                XWPFParagraph valTitle = document.createParagraph();
                XWPFRun valTitleRun = valTitle.createRun();
                valTitleRun.setBold(true);
                valTitleRun.setText("VALIDACIONES CUMPLIDAS:");
                
                List<RefinementApproveRequestDTO.ValidationItem> validations = parseValidationItems(c.getPassedJson());
                if (validations.isEmpty()) {
                    XWPFParagraph noVal = document.createParagraph();
                    noVal.createRun().setText("(Sin validaciones registradas)");
                } else {
                    for (RefinementApproveRequestDTO.ValidationItem item : validations) {
                        XWPFParagraph valLine = document.createParagraph();
                        XWPFRun valRun = valLine.createRun();
                        valRun.setText("• " + toSpanishValidationName(item.getValidationName()) + ": " + toSpanishValidationMessage(item));
                    }
                }
            }

            document.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No fue posible generar el archivo DOCX", ex);
        }
    }

    private byte[] buildDocContent(List<RefinementApprovedCase> cases) {
        String report = buildReportText(cases)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\n", "<br/>");

        String htmlDoc = "<html><head><meta charset=\"UTF-8\"></head><body>" + report + "</body></html>";
        return htmlDoc.getBytes(StandardCharsets.UTF_8);
    }

    private String toPdfSafeText(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }

        StringBuilder safe = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            // WinAnsi-safe subset for PDType1Font.HELVETICA.
            if (ch == '\t' || ch == '\n' || ch == '\r' || ch == '\u2022' || (ch >= 32 && ch <= 255)) {
                safe.append(ch);
            } else {
                safe.append('?');
            }
        }
        return safe.toString();
    }

    private String formatDate(LocalDateTime value) {
        if (value == null) {
            return "";
        }
        return value.toLocalDate().toString();
    }

    private String toSpanishValidationName(String rawName) {
        String normalized = normalizeValidationKey(rawName);
        return switch (normalized) {
            case "independent", "criterios-invest.independent", "criterios-invest.independiente" -> "criterios-invest.independiente";
            case "negotiable", "criterios-invest.negotiable", "criterios-invest.negociable" -> "criterios-invest.negociable";
            case "valuable", "criterios-invest.valuable", "criterios-invest.valiosa" -> "criterios-invest.valiosa";
            case "estimable", "criterios-invest.estimable" -> "criterios-invest.estimable";
            case "small", "criterios-invest.small", "criterios-invest.pequena", "criterios-invest.peque\u00f1a" -> "criterios-invest.pequena";
            case "testable", "criterios-invest.testable" -> "criterios-invest.testable";
            case "clear", "estructura-basica.claridad" -> "estructura-basica.claridad";
            case "estructura-basica.formato-estandar" -> "estructura-basica.formato-estandar";
            case "criterios-aceptacion.existencia" -> "criterios-aceptacion.existencia";
            case "ambiguedades" -> "ambiguedades";
            case "datos-sensibles", "datos sensibles" -> "datos-sensibles";
            case "consistent", "consistencia" -> "consistencia";
            default -> rawName == null || rawName.isBlank() ? "validacion" : rawName;
        };
    }

    private String toSpanishValidationMessage(RefinementApproveRequestDTO.ValidationItem item) {
        String normalized = normalizeValidationKey(item == null ? null : item.getValidationName());
        return switch (normalized) {
            case "estructura-basica.formato-estandar" -> "La historia contiene explicitamente las tres partes requeridas: rol, funcionalidad y beneficio.";
            case "clear", "estructura-basica.claridad" -> "La oracion principal expresa un unico objetivo y no contiene terminos ambiguos de calidad o desempeno.";
            case "criterios-aceptacion.existencia" -> "La HU incluye criterios de aceptacion explicitos en formato Gherkin.";
            case "independent", "criterios-invest.independent", "criterios-invest.independiente" -> "No se mencionan dependencias externas ni referencias a otras historias.";
            case "negotiable", "criterios-invest.negotiable", "criterios-invest.negociable" -> "La HU describe que necesita el usuario sin imponer detalles tecnicos de implementacion.";
            case "valuable", "criterios-invest.valuable", "criterios-invest.valiosa" -> "El beneficio es claro y aporta valor directo al usuario final.";
            case "estimable", "criterios-invest.estimable" -> "La funcionalidad esta suficientemente acotada para estimar su esfuerzo.";
            case "small", "criterios-invest.small", "criterios-invest.pequena", "criterios-invest.peque\u00f1a" -> "La HU describe una sola funcionalidad principal.";
            case "testable", "criterios-invest.testable" -> "Los criterios de aceptacion son verificables y no dependen de interpretacion subjetiva.";
            case "ambiguedades" -> "No se identifican terminos ambiguos que requieran contexto adicional.";
            case "datos-sensibles", "datos sensibles" -> "La HU no menciona datos sensibles.";
            case "consistent", "consistencia" -> "La historia mantiene consistencia con el dominio funcional.";
            default -> item == null || item.getMessage() == null || item.getMessage().isBlank()
                    ? "Cumple con la validacion." : item.getMessage();
        };
    }

    private String normalizeValidationKey(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toLowerCase();
    }

    @Override
    public List<RefinementApprovedCaseResponseDTO> getRefinementHistory(String orgId, int limit) {
        int normalizedLimit = Math.max(1, Math.min(limit, 20));
        return refinementApprovedCaseRepository
                .findByOrganizationIdOrderByApprovedAtDesc(orgId, PageRequest.of(0, normalizedLimit))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private String sanitize(String input) {
        // Sanitización básica para evitar inyección
        return input.replaceAll("[<>]", "");
    }

    private UserStoryInvestResponseDTO parseInvestResponse(JsonNode root, int defaultCode, String requestOriginalUserStory) {
        root = unwrapPayload(root);

        UserStoryInvestResponseDTO.UserStoryInvestResponseDTOBuilder builder = UserStoryInvestResponseDTO.builder();
        boolean success = root.path("success").asBoolean(!root.path("validations_failed").isArray());
        int code = root.path("code").asInt(root.path("status_code").asInt(defaultCode));

        JsonNode summary = root.has("validation_summary") ? root.path("validation_summary") : root.path("validationSummary");
        int totalValidations = summary.path("total_validations").asInt(summary.path("total_rules").asInt());
        int totalPassed = summary.path("total_passed").asInt(summary.path("passed").asInt());
        int totalFailed = summary.path("total_failed").asInt(summary.path("failed").asInt());
        int scorePercentage = summary.path("score_percentage").asInt(summary.path("score_porcentage").asInt());
        double passRate = summary.path("pass_rate").asDouble(scorePercentage);
        String originalUserStory = firstNonBlankText(
            summary,
            "original_user_story",
            "originalUserStory"
        );
        if (originalUserStory == null) {
            originalUserStory = firstNonBlankText(
                root,
                "original_user_story",
                "originalUserStory"
            );
        }
        if (originalUserStory == null) {
            originalUserStory = requestOriginalUserStory;
        }
        String refinedUserStory = firstNonBlankText(
                summary,
                "refined_user_story",
                "refinedUserStory"
        );
        if (refinedUserStory == null) {
            refinedUserStory = firstNonBlankText(
                    root,
                    "refined_user_story",
                    "refinedUserStory"
            );
        }
        builder.validationSummary(UserStoryInvestResponseDTO.ValidationSummary.builder()
            .totalValidations(totalValidations)
            .totalPassed(totalPassed)
            .totalFailed(totalFailed)
            .passRate(passRate)
            .originalUserStory(originalUserStory == null ? "" : originalUserStory)
            .refinedUserStory(refinedUserStory == null ? "" : refinedUserStory)
                .build());

        List<UserStoryInvestResponseDTO.ValidationItem> passedList = new ArrayList<>();
        List<UserStoryInvestResponseDTO.ValidationItem> failedList = new ArrayList<>();

        // New n8n contract: separate passed/failed arrays
        JsonNode passedNode = root.path("passed");
        if (passedNode.isArray()) {
            for (JsonNode v : passedNode) {
                passedList.add(UserStoryInvestResponseDTO.ValidationItem.builder()
                        .validationName(readText(v, "validation_name", "rule"))
                        .value(readText(v, "value"))
                        .message(readText(v, "message", "description"))
                        .build());
            }
        }

        JsonNode failedItemsNode = root.path("failed");
        if (failedItemsNode.isArray()) {
            for (JsonNode v : failedItemsNode) {
                failedList.add(UserStoryInvestResponseDTO.ValidationItem.builder()
                        .validationName(readText(v, "validation_name", "rule"))
                        .value(readText(v, "value"))
                        .message(readText(v, "message", "description"))
                        .build());
            }
        }

        // Legacy format: single validations array with passed boolean
        JsonNode validationsNode = root.path("validations");
        if (passedList.isEmpty() && failedList.isEmpty() && validationsNode.isArray()) {
            for (JsonNode v : validationsNode) {
                UserStoryInvestResponseDTO.ValidationItem item = UserStoryInvestResponseDTO.ValidationItem.builder()
                        .validationName(readText(v, "rule", "validation_name"))
                        .value(readText(v, "value"))
                        .message(readText(v, "description", "message"))
                        .build();
                if (readBoolean(v, "passed")) {
                    passedList.add(item);
                } else {
                    failedList.add(item);
                }
            }
        }

        // Alternate format support: validations_failed: [{ message: "..." }]
        JsonNode legacyFailedNode = root.path("validations_failed");
        if (passedList.isEmpty() && failedList.isEmpty() && legacyFailedNode.isArray()) {
            for (JsonNode f : legacyFailedNode) {
                failedList.add(UserStoryInvestResponseDTO.ValidationItem.builder()
                        .validationName("Validation")
                        .value("")
                        .message(f.path("message").asText("Regla INVEST no cumplida"))
                        .build());
            }
            int total = failedList.size();
            builder.validationSummary(UserStoryInvestResponseDTO.ValidationSummary.builder()
                    .totalValidations(total)
                    .totalPassed(0)
                    .totalFailed(total)
                    .passRate(0.0)
                    .originalUserStory(originalUserStory == null ? "" : originalUserStory)
                    .refinedUserStory("")
                    .build());
            success = false;
            if (code == 200) {
                code = 400;
            }
        }

        if (!success && code == 200) {
            code = 400;
        }

        // Keep body contract consistent for clients: 200 => success=true, error codes => success=false.
        if (code >= 400) {
            success = false;
        } else if (code >= 200 && code < 300) {
            success = true;
        }

        builder.success(success);
        builder.code(code);

        builder.passed(passedList);
        builder.failed(failedList);
        return builder.build();
    }

    private UserStoryInvestResponseDTO tryParseInvestErrorResponse(HttpStatusCodeException ex,
                                                                   String requestOriginalUserStory) {
        String responseBody = ex.getResponseBodyAsString();
        if (responseBody == null || responseBody.isBlank()) {
            log.warn("INVEST error response body is empty for status {}", ex.getStatusCode().value());
            return null;
        }

        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode payload = findInvestPayload(root);
            if (payload == null || payload.isMissingNode() || payload.isNull()) {
                log.warn("INVEST 422/4xx body received but no validation payload found. Body sample: {}",
                        responseBody.length() > 500 ? responseBody.substring(0, 500) : responseBody);
                return null;
            }
            return parseInvestResponse(payload, ex.getStatusCode().value(), requestOriginalUserStory);
        } catch (Exception parseException) {
            log.warn("Failed to parse INVEST error payload. Body sample: {}",
                    responseBody.length() > 500 ? responseBody.substring(0, 500) : responseBody);
            return buildFallbackResponse(ex.getStatusCode().value(), responseBody, requestOriginalUserStory);
        }
    }

    private boolean containsInvestValidationPayload(JsonNode root) {
        root = findInvestPayload(root);
        if (root == null || root.isMissingNode() || root.isNull()) {
            return false;
        }

        return root.has("validations")
                || root.has("validations_failed")
                || root.has("validation_summary")
                || root.has("validationSummary");
    }

    private JsonNode unwrapPayload(JsonNode root) {
        if (root == null || root.isMissingNode() || root.isNull()) {
            return root;
        }

        if (root.isArray() && !root.isEmpty()) {
            root = root.get(0);
        }

        if (root != null && root.isObject() && root.has("data") && root.path("data").isObject()) {
            root = root.path("data");
        }

        return root;
    }

    private JsonNode findInvestPayload(JsonNode root) {
        if (root == null || root.isMissingNode() || root.isNull()) {
            return root;
        }

        JsonNode direct = unwrapPayload(root);
        if (isInvestPayload(direct)) {
            return direct;
        }

        if (direct.isObject()) {
            var fields = direct.fields();
            while (fields.hasNext()) {
                JsonNode candidate = findInvestPayload(fields.next().getValue());
                if (isInvestPayload(candidate)) {
                    return candidate;
                }
            }
        }

        if (direct.isArray()) {
            for (JsonNode item : direct) {
                JsonNode candidate = findInvestPayload(item);
                if (isInvestPayload(candidate)) {
                    return candidate;
                }
            }
        }

        // Some providers return the payload JSON stringified inside "data" or similar keys.
        if (direct.isTextual()) {
            try {
                JsonNode parsed = objectMapper.readTree(direct.asText());
                JsonNode candidate = findInvestPayload(parsed);
                if (isInvestPayload(candidate)) {
                    return candidate;
                }
            } catch (Exception ignore) {
                // not JSON text, ignore
            }
        }

        return direct;
    }

    private boolean isInvestPayload(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull() || !node.isObject()) {
            return false;
        }
        return node.has("validations")
                || node.has("validations_failed")
                || node.has("validation_summary")
                || node.has("validationSummary");
    }

    private String readText(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode value = node.path(key);
            if (!value.isMissingNode() && !value.isNull()) {
                return value.asText();
            }
        }
        return "";
    }

    private String readNullableText(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode value = node.path(key);
            if (!value.isMissingNode()) {
                return value.isNull() ? null : value.asText();
            }
        }
        return null;
    }

    private boolean readBoolean(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode value = node.path(key);
            if (!value.isMissingNode() && !value.isNull()) {
                return value.asBoolean();
            }
        }
        return false;
    }

    private String firstNonBlankText(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode value = node.path(key);
            if (!value.isMissingNode() && !value.isNull()) {
                String text = value.asText();
                if (text != null && !text.isBlank()) {
                    return text;
                }
            }
        }
        return null;
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private UserStoryInvestResponseDTO buildFallbackResponse(int code,
                                                             String rawBody,
                                                             String requestOriginalUserStory) {
        String description = rawBody == null ? "Respuesta vacia del validador INVEST" : rawBody;
        if (description.length() > 400) {
            description = description.substring(0, 400);
        }

        int normalizedCode = (code >= 200 && code < 300) ? 400 : code;

        return UserStoryInvestResponseDTO.builder()
                .success(false)
                .code(normalizedCode)
                .validationSummary(UserStoryInvestResponseDTO.ValidationSummary.builder()
                        .totalValidations(1)
                        .totalPassed(0)
                        .totalFailed(1)
                        .passRate(0.0)
                    .originalUserStory(requestOriginalUserStory == null ? "" : requestOriginalUserStory)
                        .refinedUserStory("")
                        .build())
                .failed(List.of(UserStoryInvestResponseDTO.ValidationItem.builder()
                        .validationName("WebhookResponse")
                        .value("")
                        .message(description)
                        .build()))
                .build();
    }

    private boolean isCaseApprovable(UserStoryInvestResponseDTO response) {
        if (response == null || response.getValidationSummary() == null) {
            return false;
        }

        boolean topLevelApproved = response.isSuccess() && response.getCode() == 200;
        boolean failedCountApproved = response.getValidationSummary().getTotalFailed() == 0;
        boolean failedListApproved = response.getFailed() == null || response.getFailed().isEmpty();

        return topLevelApproved && failedCountApproved && failedListApproved;
    }

    private List<RefinementApproveRequestDTO.ValidationItem> toApprovalItems(List<UserStoryInvestResponseDTO.ValidationItem> source) {
        if (source == null || source.isEmpty()) {
            return List.of();
        }

        return source.stream()
                .map(item -> RefinementApproveRequestDTO.ValidationItem.builder()
                        .validationName(item.getValidationName())
                        .value(item.getValue())
                        .message(item.getMessage())
                        .build())
                .toList();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No fue posible serializar el detalle de validaciones", ex);
        }
    }

    private List<RefinementApproveRequestDTO.ValidationItem> parseValidationItems(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<RefinementApproveRequestDTO.ValidationItem>>() { });
        } catch (Exception ex) {
            log.warn("No fue posible parsear validation items del historico de refinamiento", ex);
            return List.of();
        }
    }

    private RefinementApprovedCaseResponseDTO toResponse(RefinementApprovedCase entity) {
        return RefinementApprovedCaseResponseDTO.builder()
                .id(entity.getId())
                .organizationId(entity.getOrganizationId())
                .userInput(entity.getUserInput())
                .refinedUserStory(entity.getRefinedUserStory())
                .totalValidations(entity.getTotalValidations())
                .totalPassed(entity.getTotalPassed())
                .totalFailed(entity.getTotalFailed())
                .passRate(entity.getPassRate())
                .passed(parseValidationItems(entity.getPassedJson()))
                .failed(parseValidationItems(entity.getFailedJson()))
                .approved(entity.isApproved())
                .approvedBy(resolveUsername(entity.getApprovedBy()))
                .approvedById(entity.getApprovedBy())
                .approvedAt(entity.getApprovedAt())
                .exported(entity.isExported())
                .exportedBy(entity.getExportedBy())
                .exportedAt(entity.getExportedAt())
                .build();
    }

    private String resolveUsername(String userId) {
        if (userId == null || userId.isBlank()) {
            return userId;
        }

        return userRepository.findById(userId)
                .map(user -> firstNonBlank(user.getUsername(), user.getEmail(), userId))
                .orElse(userId);
    }
}
