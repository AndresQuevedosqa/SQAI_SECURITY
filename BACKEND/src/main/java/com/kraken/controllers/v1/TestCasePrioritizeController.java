package com.kraken.controllers.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kraken.enums.JobStatus;
import com.kraken.services.v1.AsyncTaskService;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/test-cases/prioritize")
@RequiredArgsConstructor
public class TestCasePrioritizeController {


    private final com.kraken.services.v1.TestCasePrioritizeService prioritizeService;
    private final AsyncTaskService asyncTaskService;
    private final SecurityUtils securityUtils;
    private final ObjectMapper objectMapper;

    /**
     * Flag para el patrón async (BUG-04: SWA Linked Backend corta a los 45s).
     * Default {@code false} (síncrono legacy, sin regresión).
     */
    @Value("${slow.n8n.async-enabled:false}")
    private boolean asyncEnabled;

    @PostMapping(value = "/all", consumes = "application/json", produces = "application/json")
    public ResponseEntity<?> prioritize(
            @org.springframework.web.bind.annotation.RequestBody java.util.List<com.kraken.dto.requests.v1.TestCasePrioritizeRequestDTO> requestList) {
        if (asyncEnabled) {
            return submitAsync(requestList);
        }
        return ResponseEntity.ok(prioritizeService.prioritize(requestList));
    }

    /**
     * Crea una tarea async y responde 202 con taskId + statusUrl. El trabajo
     * serializa el mismo DTO que devolvía el modo síncrono, de modo que el
     * frontend (tras el polling) recibe la misma forma.
     */
    private ResponseEntity<JsonNode> submitAsync(
            java.util.List<com.kraken.dto.requests.v1.TestCasePrioritizeRequestDTO> requestList) {
        String createdBy = null;
        try {
            createdBy = securityUtils.getCurrentAuthenticatedUser().getId();
        } catch (Exception ignore) {
            // queda null
        }

        String taskId = asyncTaskService.submit("PRIORITIZE", createdBy, () ->
                objectMapper.writeValueAsString(prioritizeService.prioritize(requestList)));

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

}
