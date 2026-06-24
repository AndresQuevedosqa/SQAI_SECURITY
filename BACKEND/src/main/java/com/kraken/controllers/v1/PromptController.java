package com.kraken.controllers.v1;

import com.kraken.annotations.CheckOrganizationActive;
import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.PromptRequestDTO;
import com.kraken.dto.responses.v1.PromptResponseDTO;
import com.kraken.dto.ApiResponse;
import com.kraken.dto.ApiResponseUtil;
import com.kraken.enums.Permission;
import com.kraken.services.v1.PromptServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Controlador REST para la gestión de prompts.
 * Expone endpoints que permiten:
 * <ul>
 * <li>Obtener todos los prompts, con filtros opcionales por nombre, creador y
 * fecha de creación.</li>
 * <li>Consultar un prompt específico por su ID.</li>
 * <li>Crear un nuevo prompt a partir de un DTO de solicitud.</li>
 * <li>Actualizar un prompt existente identificado por su ID.</li>
 * <li>Eliminar un prompt por su ID.</li>
 * <li>Aprobar un prompt.</li>
 * <li>Desaprobar un prompt.</li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/prompts")
@RequiredArgsConstructor
public class PromptController {

        private final PromptServiceInterface service;

        @GetMapping
        @CheckOrganizationActive
        @RequirePermission(Permission.PROMPTS_INDEX)
        public ResponseEntity<List<PromptResponseDTO>> getAll(
                        @RequestParam(value = "name", required = false) String name,
                        @RequestParam(value = "created_by", required = false) String createdBy,
                        @RequestParam(value = "created_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdDate) {
                return ResponseEntity.ok(service.getAll(name, createdBy, createdDate));
        }

        @GetMapping("/{id}")
        @RequirePermission(Permission.PROMPTS_INDEX)
        public ResponseEntity<PromptResponseDTO> getById(@PathVariable Long id) {
                return ResponseEntity.ok(service.getById(id));
        }

        @PostMapping
        @CheckOrganizationActive
        @RequirePermission(Permission.PROMPTS_CREATE)
        public ResponseEntity<ApiResponse<PromptResponseDTO>> create(@Valid @RequestBody PromptRequestDTO request) {
                try {
                        PromptResponseDTO created = service.create(request);
                        return ResponseEntity.status(HttpStatus.CREATED)
                                        .body(ApiResponse.<PromptResponseDTO>builder()
                                                        .success(true)
                                                        .message(ApiResponseUtil.getMensajeGlobal(
                                                                        HttpStatus.CREATED.value(), "prompt"))
                                                        .data(created)
                                                        .status(HttpStatus.CREATED.value())
                                                        .build());
                } catch (Exception e) {
                        String technicalMsg = e.getMessage() != null ? e.getMessage() : "";
                        boolean isDuplicate = technicalMsg.contains("Duplicate entry")
                                        || technicalMsg.contains("constraint [prompts.uk_prompts_name]");
                        boolean isDbError = technicalMsg.toLowerCase().contains("sql")
                                        || technicalMsg.toLowerCase().contains("database")
                                        || technicalMsg.toLowerCase().contains("constraint")
                                        || technicalMsg.toLowerCase().contains("jdbc")
                                        || technicalMsg.toLowerCase().contains("hibernate")
                                        || technicalMsg.toLowerCase().contains("could not execute statement");
                        String userMessage = isDuplicate
                                        ? "Ya existe un prompt con ese nombre. Por favor elige otro nombre."
                                        : ApiResponseUtil.getMensajeGlobal(HttpStatus.BAD_REQUEST.value(), "prompt");
                        String errorMsg = isDbError ? "Error de base de datos" : technicalMsg;
                        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                        .body(ApiResponse.<PromptResponseDTO>builder()
                                                        .success(false)
                                                        .message(userMessage)
                                                        .status(HttpStatus.BAD_REQUEST.value())
                                                        .errors(List.of(Map.of(
                                                                        "field", "general",
                                                                        "message", errorMsg)))
                                                        .build());
                }
        }

        @PutMapping("/{id}")
        @CheckOrganizationActive
        @RequirePermission(Permission.PROMPTS_EDIT)
        public ResponseEntity<ApiResponse<PromptResponseDTO>> update(@PathVariable Long id,
                        @Valid @RequestBody PromptRequestDTO request) {
                try {
                        PromptResponseDTO updated = service.update(id, request);
                        return ResponseEntity.status(HttpStatus.OK)
                                        .body(ApiResponse.<PromptResponseDTO>builder()
                                                        .success(true)
                                                        .message(ApiResponseUtil.getMensajeGlobal(HttpStatus.OK.value(),
                                                                        "prompt"))
                                                        .data(updated)
                                                        .status(HttpStatus.OK.value())
                                                        .build());
                } catch (Exception e) {
                        String technicalMsg = e.getMessage() != null ? e.getMessage() : "";
                        boolean isDbError = technicalMsg.toLowerCase().contains("sql")
                                        || technicalMsg.toLowerCase().contains("database")
                                        || technicalMsg.toLowerCase().contains("constraint")
                                        || technicalMsg.toLowerCase().contains("jdbc")
                                        || technicalMsg.toLowerCase().contains("hibernate")
                                        || technicalMsg.toLowerCase().contains("could not execute statement");
                        String userMessage = ApiResponseUtil.getMensajeGlobal(HttpStatus.BAD_REQUEST.value(), "prompt");
                        String errorMsg = isDbError ? "Error de base de datos" : technicalMsg;
                        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                        .body(ApiResponse.<PromptResponseDTO>builder()
                                                        .success(false)
                                                        .message(userMessage)
                                                        .status(HttpStatus.BAD_REQUEST.value())
                                                        .errors(List.of(Map.of(
                                                                        "field", "general",
                                                                        "message", errorMsg)))
                                                        .build());
                }
        }

        @DeleteMapping("/{id}")
        @CheckOrganizationActive
        @RequirePermission(Permission.PROMPTS_DELETE)
        public ResponseEntity<ApiResponse<Object>> delete(@PathVariable Long id) {
                try {
                        service.delete(id);
                        return ResponseEntity.status(HttpStatus.NO_CONTENT)
                                        .body(ApiResponse.builder()
                                                        .success(true)
                                                        .message(ApiResponseUtil.getMensajeGlobal(
                                                                        HttpStatus.NO_CONTENT.value(), "prompt"))
                                                        .status(HttpStatus.NO_CONTENT.value())
                                                        .build());
                } catch (Exception e) {
                        String technicalMsg = e.getMessage() != null ? e.getMessage() : "";
                        boolean isDbError = technicalMsg.toLowerCase().contains("sql")
                                        || technicalMsg.toLowerCase().contains("database")
                                        || technicalMsg.toLowerCase().contains("constraint")
                                        || technicalMsg.toLowerCase().contains("jdbc")
                                        || technicalMsg.toLowerCase().contains("hibernate")
                                        || technicalMsg.toLowerCase().contains("could not execute statement");
                        String userMessage = ApiResponseUtil.getMensajeGlobal(HttpStatus.BAD_REQUEST.value(), "prompt");
                        String errorMsg = isDbError ? "Error de base de datos" : technicalMsg;
                        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                        .body(ApiResponse.builder()
                                                        .success(false)
                                                        .message(userMessage)
                                                        .status(HttpStatus.BAD_REQUEST.value())
                                                        .errors(List.of(Map.of(
                                                                        "field", "general",
                                                                        "message", errorMsg)))
                                                        .build());
                }
        }

        @PostMapping("/{id}/approve")
        @RequirePermission(Permission.PROMPTS_APPROVE)
        public ResponseEntity<ApiResponse<PromptResponseDTO>> approve(@PathVariable Long id) {
                try {
                        PromptResponseDTO approved = service.approve(id);
                        return ResponseEntity.status(HttpStatus.OK)
                                        .body(ApiResponse.<PromptResponseDTO>builder()
                                                        .success(true)
                                                        .message(ApiResponseUtil.getMensajeGlobal(HttpStatus.OK.value(),
                                                                        "prompt"))
                                                        .data(approved)
                                                        .status(HttpStatus.OK.value())
                                                        .build());
                } catch (Exception e) {
                        String technicalMsg = e.getMessage() != null ? e.getMessage() : "";
                        boolean isDbError = technicalMsg.toLowerCase().contains("sql")
                                        || technicalMsg.toLowerCase().contains("database")
                                        || technicalMsg.toLowerCase().contains("constraint")
                                        || technicalMsg.toLowerCase().contains("jdbc")
                                        || technicalMsg.toLowerCase().contains("hibernate")
                                        || technicalMsg.toLowerCase().contains("could not execute statement");
                        String userMessage = ApiResponseUtil.getMensajeGlobal(HttpStatus.BAD_REQUEST.value(), "prompt");
                        String errorMsg = isDbError ? "Error de base de datos" : technicalMsg;
                        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                        .body(ApiResponse.<PromptResponseDTO>builder()
                                                        .success(false)
                                                        .message(userMessage)
                                                        .status(HttpStatus.BAD_REQUEST.value())
                                                        .errors(List.of(Map.of(
                                                                        "field", "general",
                                                                        "message", errorMsg)))
                                                        .build());
                }
        }

        @PostMapping("/{id}/disapprove")
        @RequirePermission(Permission.PROMPTS_DISAPPROVE)
        public ResponseEntity<ApiResponse<PromptResponseDTO>> disapprove(@PathVariable Long id) {
                try {
                        PromptResponseDTO disapproved = service.disapprove(id);
                        return ResponseEntity.status(HttpStatus.OK)
                                        .body(ApiResponse.<PromptResponseDTO>builder()
                                                        .success(true)
                                                        .message(ApiResponseUtil.getMensajeGlobal(HttpStatus.OK.value(),
                                                                        "prompt"))
                                                        .data(disapproved)
                                                        .status(HttpStatus.OK.value())
                                                        .build());
                } catch (Exception e) {
                        String technicalMsg = e.getMessage() != null ? e.getMessage() : "";
                        boolean isDbError = technicalMsg.toLowerCase().contains("sql")
                                        || technicalMsg.toLowerCase().contains("database")
                                        || technicalMsg.toLowerCase().contains("constraint")
                                        || technicalMsg.toLowerCase().contains("jdbc")
                                        || technicalMsg.toLowerCase().contains("hibernate")
                                        || technicalMsg.toLowerCase().contains("could not execute statement");
                        String userMessage = ApiResponseUtil.getMensajeGlobal(HttpStatus.BAD_REQUEST.value(), "prompt");
                        String errorMsg = isDbError ? "Error de base de datos" : technicalMsg;
                        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                        .body(ApiResponse.<PromptResponseDTO>builder()
                                                        .success(false)
                                                        .message(userMessage)
                                                        .status(HttpStatus.BAD_REQUEST.value())
                                                        .errors(List.of(Map.of(
                                                                        "field", "general",
                                                                        "message", errorMsg)))
                                                        .build());
                }
        }

        @GetMapping("/history")
        public ResponseEntity<List<PromptResponseDTO>> getHistory(
                        @RequestParam(value = "created_by", required = false) String createdBy,
                        @RequestParam(value = "created_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdDate,
                        @RequestParam(value = "approved", required = false) Boolean approved) {
                return ResponseEntity.ok(service.getAll(null, createdBy, createdDate));
        }

}
