package com.kraken.controllers.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kraken.enums.JobStatus;
import com.kraken.models.AsyncTask;
import com.kraken.models.User;
import com.kraken.services.v1.AsyncTaskService;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/**
 * Estado de tareas asíncronas genéricas (similitud, priorización, ...).
 * Forma de respuesta idéntica a {@code /ai/proxy/status/{id}} para que el
 * cliente de polling del frontend sea el mismo patrón.
 */
@RestController
@RequestMapping("/api/v1/async-tasks")
@RequiredArgsConstructor
public class AsyncTaskController {

    private final AsyncTaskService asyncTaskService;
    private final SecurityUtils securityUtils;
    private final ObjectMapper objectMapper;

    @GetMapping("/{id}")
    public ResponseEntity<JsonNode> getStatus(@PathVariable String id) {
        Optional<AsyncTask> opt = asyncTaskService.findById(id);
        if (opt.isEmpty() || !canAccess(opt.get())) {
            return notFound(id);
        }
        return ResponseEntity.ok(buildStatusBody(opt.get()));
    }

    private boolean canAccess(AsyncTask task) {
        if (task.getCreatedBy() == null) {
            return true;
        }
        try {
            User user = securityUtils.getCurrentAuthenticatedUser();
            if (user != null && user.getId() != null && user.getId().equals(task.getCreatedBy())) {
                return true;
            }
        } catch (Exception ignore) {
            // continúa a verificar cross-org
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getDetails() instanceof SecurityUtils.AuthenticatedUserContext ctx
                && ctx.isCrossOrgAccess();
    }

    private ResponseEntity<JsonNode> notFound(String id) {
        ObjectNode data = objectMapper.createObjectNode();
        data.put("requestId", id);
        data.put("errorMessage", "Task not found");
        ObjectNode body = objectMapper.createObjectNode();
        body.put("success", false);
        body.put("status", 404);
        body.set("data", data);
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    private JsonNode buildStatusBody(AsyncTask task) {
        JobStatus status = JobStatus.fromStringOrLegacy(task.getStatus());

        ObjectNode data = objectMapper.createObjectNode();
        data.put("requestId", task.getId());
        data.put("status", status.name());
        if (task.getCreatedAt() != null) {
            data.put("createdAt", task.getCreatedAt().toString());
        }
        if (task.getCompletedAt() != null) {
            data.put("completedAt", task.getCompletedAt().toString());
        }

        if (status == JobStatus.COMPLETED && task.getResult() != null) {
            data.set("result", tryParseJson(task.getResult()));
        }
        if (status == JobStatus.FAILED && task.getErrorMessage() != null && !task.getErrorMessage().isBlank()) {
            data.put("errorMessage", task.getErrorMessage());
        }

        boolean ok = status != JobStatus.FAILED;
        ObjectNode body = objectMapper.createObjectNode();
        body.put("success", ok);
        body.put("status", 200);
        body.set("data", data);
        return body;
    }

    private JsonNode tryParseJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(json);
        } catch (Exception ex) {
            ObjectNode wrapper = objectMapper.createObjectNode();
            wrapper.put("data", json);
            return wrapper;
        }
    }
}
