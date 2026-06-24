package com.kraken.controllers.v1;

import com.kraken.dto.ApiResponse;
import com.kraken.dto.requests.v1.RefinementApproveRequestDTO;
import com.kraken.dto.requests.v1.RefinementExportRequestDTO;
import com.kraken.dto.requests.v1.UserStoryInvestRequestDTO;
import com.kraken.dto.responses.v1.RefinementApprovedCaseResponseDTO;
import com.kraken.dto.responses.v1.RefinementExportDocumentDTO;
import com.kraken.dto.responses.v1.UserStoryInvestResponseDTO;
import com.kraken.dto.responses.v1.UserStoryStructureValidationResponseDTO;
import com.kraken.services.v1.UserStoryInvestServiceInterface;
import com.kraken.services.v1.UserStoryStructureValidationService;
import com.kraken.enums.Permission;
import com.kraken.annotations.RequirePermission;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.utilities.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/user-stories/invest")
@RequiredArgsConstructor
public class UserStoryInvestController {
    private final UserStoryInvestServiceInterface investService;
    private final UserStoryStructureValidationService structureValidationService;
    private final SecurityUtils securityUtils;

    @PostMapping("/validate")
    @RequirePermission(Permission.USER_STORY_INVEST_VALIDATE)
    public ResponseEntity<ApiResponse<UserStoryInvestResponseDTO>> validateInvest(
            @Valid @RequestBody UserStoryInvestRequestDTO request) {
        UserStoryInvestResponseDTO response = investService.validateInvest(request);
        String message = buildMessage(response.isSuccess());
        ApiResponse<UserStoryInvestResponseDTO> apiResponse = ApiResponse.<UserStoryInvestResponseDTO>builder()
                .success(response.isSuccess())
                .message(message)
                .data(response)
                .errors(response.isSuccess() ? null : List.of(Map.of(
                        "field", "general",
                        "message", message
                )))
                .status(response.isSuccess() ? 200 : 422)
                .build();

        return ResponseEntity.ok().body(apiResponse);
    }

    @PostMapping(value = "/validate-structure", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequirePermission(Permission.USER_STORY_INVEST_VALIDATE)
    public ResponseEntity<ApiResponse<UserStoryStructureValidationResponseDTO>> validateStructure(
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "userInput", required = false) String userInput) {
        UserStoryStructureValidationResponseDTO response = structureValidationService.validate(file, userInput);
        int status = response.getCode();

        ApiResponse<UserStoryStructureValidationResponseDTO> apiResponse = ApiResponse
                .<UserStoryStructureValidationResponseDTO>builder()
                .success(response.isSuccess())
                .message(response.getMessage())
                .data(response)
                .errors(response.isSuccess() ? null : List.of(Map.of(
                        "field", "general",
                        "message", response.getMessage()
                )))
                .status(status)
                .build();

        return ResponseEntity.status(HttpStatusCode.valueOf(status)).body(apiResponse);
    }

    @PostMapping(value = "/validate-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequirePermission(Permission.USER_STORY_INVEST_VALIDATE)
    public ResponseEntity<ApiResponse<UserStoryInvestResponseDTO>> validateInvestFile(
            @RequestPart(value = "file") MultipartFile file) {
        // Validar que el archivo existe y no está vacío
        if (file == null || file.isEmpty()) {
            String errorMessage = "El archivo es obligatorio";
            return buildErrorResponse(400, errorMessage);
        }

        // Validar que sea formato .pdf, .txt o .docx
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!(filename.endsWith(".pdf") || filename.endsWith(".txt") || filename.endsWith(".docx"))) {
            String errorMessage = "Solo se permiten archivos .pdf, .txt o .docx";
            return buildErrorResponse(422, errorMessage);
        }

        try {
            // Extraer texto del archivo
            String fileText = extractTextFromFile(file);
            
            // Crear el request DTO con el texto extraído
            UserStoryInvestRequestDTO request = new UserStoryInvestRequestDTO(fileText);
            
            // Validar la historia de usuario
            UserStoryInvestResponseDTO response = investService.validateInvest(request);
            String message = buildMessage(response.isSuccess());
            ApiResponse<UserStoryInvestResponseDTO> apiResponse = ApiResponse.<UserStoryInvestResponseDTO>builder()
                    .success(response.isSuccess())
                    .message(message)
                    .data(response)
                    .errors(response.isSuccess() ? null : List.of(Map.of(
                            "field", "general",
                            "message", message
                    )))
                    .status(response.isSuccess() ? 200 : 422)
                    .build();

            return ResponseEntity.ok().body(apiResponse);
        } catch (ResponseStatusException ex) {
            return buildErrorResponse(ex.getStatusCode().value(), ex.getReason());
        } catch (Exception ex) {
            return buildErrorResponse(500, "Error al procesar el archivo: " + ex.getMessage());
        }
    }

        @PostMapping("/refinement/approve")
        @RequirePermission(Permission.USER_STORY_INVEST_VALIDATE)
        public ResponseEntity<ApiResponse<RefinementApprovedCaseResponseDTO>> approveRefinement(
            @Valid @RequestBody RefinementApproveRequestDTO request) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = resolveOrganizationId(user);
        RefinementApprovedCaseResponseDTO result = investService.approveRefinementCase(request, user.getId(), orgId);

        ApiResponse<RefinementApprovedCaseResponseDTO> response = ApiResponse.<RefinementApprovedCaseResponseDTO>builder()
            .success(true)
            .message("Caso de refinamiento aprobado correctamente")
            .data(result)
            .errors(null)
            .status(201)
            .build();

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        @PostMapping("/refinement/export")
        @RequirePermission(Permission.USER_STORY_INVEST_VALIDATE)
        public ResponseEntity<byte[]> exportRefinement(
            @Valid @RequestBody RefinementExportRequestDTO request) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = resolveOrganizationId(user);
        RefinementExportDocumentDTO result = investService.exportApprovedRefinementCases(request, user.getId(), orgId);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(result.getContentType()))
                .header("Content-Disposition", "attachment; filename=\"" + result.getFileName() + "\"")
                .header("X-Exported-Count", String.valueOf(result.getExportedCount()))
                .body(result.getContent());
        }

        @GetMapping("/refinement/history")
        @RequirePermission(Permission.USER_STORY_INVEST_VALIDATE)
        public ResponseEntity<ApiResponse<List<RefinementApprovedCaseResponseDTO>>> getRefinementHistory(
            @RequestParam(defaultValue = "20") int limit) {
        User user = securityUtils.getCurrentAuthenticatedUser();
        String orgId = resolveOrganizationId(user);
        List<RefinementApprovedCaseResponseDTO> result = investService.getRefinementHistory(orgId, limit);

        ApiResponse<List<RefinementApprovedCaseResponseDTO>> response = ApiResponse
            .<List<RefinementApprovedCaseResponseDTO>>builder()
            .success(true)
            .message("Historico de refinamiento consultado correctamente")
            .data(result)
            .errors(null)
            .status(200)
            .build();

        return ResponseEntity.ok(response);
        }

    private String extractTextFromFile(MultipartFile file) throws Exception {
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);

        try {
            if (filename.endsWith(".txt")) {
                return new String(file.getBytes(), StandardCharsets.UTF_8);
            }
            if (filename.endsWith(".pdf")) {
                try (PDDocument doc = PDDocument.load(file.getBytes())) {
                    return new PDFTextStripper().getText(doc);
                }
            }
            if (filename.endsWith(".docx")) {
                try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(file.getBytes()));
                     XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
                    return extractor.getText();
                }
            }
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No fue posible leer el archivo. Verifica formato y contenido.", ex);
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Formato no soportado. Solo se permiten archivos .txt, .pdf y .docx");
    }

    private ResponseEntity<ApiResponse<UserStoryInvestResponseDTO>> buildErrorResponse(int status, String message) {
        ApiResponse<UserStoryInvestResponseDTO> apiResponse = ApiResponse.<UserStoryInvestResponseDTO>builder()
                .success(false)
                .message(message)
                .data(null)
                .errors(List.of(Map.of(
                        "field", "general",
                        "message", message
                )))
                .status(status)
                .build();

        return ResponseEntity.status(HttpStatusCode.valueOf(status)).body(apiResponse);
    }

    private String buildMessage(boolean success) {
        return success
                ? "Validación INVEST completada correctamente"
                : "La historia de usuario no cumple con todos los criterios INVEST";
    }

    private String resolveOrganizationId(User user) {
        Organization org = user.getDefaultOrganization();
        if (org == null || org.getId() == null || org.getId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Authenticated user has no default organization");
        }
        return org.getId();
    }
}
