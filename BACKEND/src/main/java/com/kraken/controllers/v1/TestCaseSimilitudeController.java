package com.kraken.controllers.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kraken.dto.responses.v1.TestCaseVectorSyncResultDTO;
import com.kraken.enums.JobStatus;
import com.kraken.enums.Permission;
import com.kraken.annotations.RequirePermission;
import com.kraken.dto.responses.v1.TestCaseVectorSyncCountersDTO;
import com.kraken.services.v1.AsyncTaskService;
import com.kraken.services.v1.TestCaseVectorSyncService;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.kraken.dto.ApiResponse;
import com.kraken.dto.ApiResponseUtil;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/test-cases/similitude")
@RequiredArgsConstructor
public class TestCaseSimilitudeController {


    private final TestCaseVectorSyncService service;
    private final com.kraken.services.v1.TestCaseSimilitudeService similitudeService;
    private final AsyncTaskService asyncTaskService;
    private final SecurityUtils securityUtils;
    private final ObjectMapper objectMapper;

    /**
     * Flag para el patrón async (BUG-04: SWA Linked Backend corta a los 45s).
     * Cuando es {@code true}, el endpoint responde 202 + taskId y el cliente hace
     * polling de {@code GET /api/v1/async-tasks/{id}}. Default {@code false}
     * (comportamiento síncrono legacy, sin regresión).
     */
    @Value("${slow.n8n.async-enabled:false}")
    private boolean asyncEnabled;

    @PostMapping(value = "/all", consumes = "application/json", produces = "application/json")
    public ResponseEntity<?> similitude(
            @org.springframework.web.bind.annotation.RequestBody java.util.List<com.kraken.dto.requests.v1.TestCaseSimilitudeRequestDTO> requestList) {

        if (asyncEnabled) {
            return submitAsync(requestList);
        }

        try {
            com.kraken.dto.responses.v1.TestCaseSimilitudeResponseDTO result = similitudeService.similitude(requestList);
            return ResponseEntity.status(HttpStatus.OK)
                .body(buildSuccess(result));
        } catch (Exception e) {
            return buildError(e);
        }
    }

    /**
     * F (BUG-04) — Crea una tarea async y responde 202 con taskId + statusUrl.
     * El trabajo serializa EXACTAMENTE el mismo ApiResponse que devolvía el modo
     * síncrono, de modo que el frontend (tras el polling) recibe la misma forma.
     */
    private ResponseEntity<JsonNode> submitAsync(
            java.util.List<com.kraken.dto.requests.v1.TestCaseSimilitudeRequestDTO> requestList) {
        String createdBy = null;
        try {
            createdBy = securityUtils.getCurrentAuthenticatedUser().getId();
        } catch (Exception ignore) {
            // queda null — la tarea es accesible por cualquiera autenticado
        }

        String taskId = asyncTaskService.submit("SIMILITUDE", createdBy, () ->
                objectMapper.writeValueAsString(buildSuccess(similitudeService.similitude(requestList))));

        ObjectNode data = objectMapper.createObjectNode();
        data.put("requestId", taskId);
        data.put("status", JobStatus.PENDING.name());
        data.put("statusUrl", "/api/v1/async-tasks/" + taskId);
        ObjectNode body = objectMapper.createObjectNode();
        body.put("success", true);
        body.put("status", 202);
        body.set("data", data);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .header("X-Request-Id", taskId)
                .body(body);
    }

    private ApiResponse<com.kraken.dto.responses.v1.TestCaseSimilitudeResponseDTO> buildSuccess(
            com.kraken.dto.responses.v1.TestCaseSimilitudeResponseDTO result) {
        return ApiResponse.<com.kraken.dto.responses.v1.TestCaseSimilitudeResponseDTO>builder()
                .success(true)
                .message(ApiResponseUtil.getMensajeGlobal(HttpStatus.OK.value(), "similitud de casos de prueba"))
                .data(result)
                .status(HttpStatus.OK.value())
                .build();
    }

    private ResponseEntity<?> buildError(Exception e) {
        String technicalMsg = e.getMessage() != null ? e.getMessage() : "";
        boolean isDbError = technicalMsg.toLowerCase().contains("sql")
            || technicalMsg.toLowerCase().contains("database")
            || technicalMsg.toLowerCase().contains("constraint")
            || technicalMsg.toLowerCase().contains("jdbc")
            || technicalMsg.toLowerCase().contains("hibernate")
            || technicalMsg.toLowerCase().contains("could not execute statement");
        String userMessage = ApiResponseUtil.getMensajeGlobal(HttpStatus.BAD_REQUEST.value(), "similitud de casos de prueba");
        String errorMsg = isDbError ? "Error de base de datos" : technicalMsg;
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.builder()
                .success(false)
                .message(userMessage)
                .status(HttpStatus.BAD_REQUEST.value())
                .errors(java.util.List.of(java.util.Map.of(
                    "field", "general",
                    "message", errorMsg)))
                .build());
    }

}
