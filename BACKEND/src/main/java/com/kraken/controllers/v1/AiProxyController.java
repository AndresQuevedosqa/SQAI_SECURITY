package com.kraken.controllers.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kraken.annotations.CheckOrganizationActive;
import com.kraken.annotations.RequirePermission;
import com.kraken.dto.responses.v1.FileUploadResponseDTO;
import com.kraken.enums.JobStatus;
import com.kraken.enums.Permission;
import com.kraken.models.TestCaseRequest;
import com.kraken.models.User;
import com.kraken.services.v1.AiJobService;
import com.kraken.services.v1.AiProxyService;
import com.kraken.services.v1.FileStorageService;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.util.StringUtils;
import com.kraken.services.v1.PromptService;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Controlador REST que actúa como proxy y manejador de archivos para integraciones de IA.
 * <ul>
 *   <li>Reenviar peticiones JSON directamente al servicio de proxy ({@link #proxy(JsonNode)}).</li>
 *   <li>Reenviar peticiones multipart con archivo y payload al servicio de proxy ({@link #proxyWithFile(java.util.Map, String, MultipartFile)}).</li>
 *   <li>Subir archivos PDF o TXT al servidor y obtener su URL pública ({@link #upload(MultipartFile)}).</li>
 *   <li>Consultar el estado de salud del servicio ({@link #health()}).</li>
 * </ul>
 * Incluye validaciones básicas de archivos (solo PDF/TXT)
 */

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
public class AiProxyController {

    private final AiProxyService aiProxyService;
    private final AiJobService aiJobService;
    private final SecurityUtils securityUtils;
    private final FileStorageService fileStorageService;
    private final PromptService promptService;
    private final ObjectMapper objectMapper;
    private final com.sqai.strategies.service.FileParsingService fileParsingService;

    /**
     * Opción 2 (file generation). Cuando es {@code true}, la generación con archivo
     * extrae el texto en el backend (Tika, vía {@link com.sqai.strategies.service.FileParsingService})
     * y lo rutea por el path JSON (que ya funciona), en vez de enviar el binario a n8n.
     * Default {@code false} = comportamiento histórico (binario a n8n / F8.6).
     * Activación: {@code AI_PROXY_FILE_EXTRACT_ENABLED=true}.
     */
    @Value("${ai.proxy.file-extract-enabled:false}")
    private boolean fileExtractEnabled;

    /**
     * F8 feature flag. Cuando es {@code false} (default), el endpoint mantiene
     * el comportamiento histórico síncrono (200 con resultado inline). Cuando
     * es {@code true}, el handler delega a {@link AiJobService} y responde 202
     * con jobId + statusUrl para que el frontend haga polling.
     *
     * <p>Activación segura vía env var en ACA:
     * {@code az containerapp update --set-env-vars AI_PROXY_ASYNC_ENABLED=true}
     */
    @Value("${ai.proxy.async-enabled:false}")
    private boolean asyncEnabled;

    // JSON proxy. Comportamiento depende del feature flag ai.proxy.async-enabled.
    @PostMapping(value = "/proxy", consumes = MediaType.APPLICATION_JSON_VALUE)
    @CheckOrganizationActive
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<JsonNode> proxy(@RequestBody JsonNode payload) {
        // Procesar payload para manejar promptId si está presente (igual en ambos modos)
        JsonNode processedPayload = processPayloadWithPromptId(payload);

        // F8: modo async — submit + 202 inmediato. Cliente polls /status/{requestId}.
        if (asyncEnabled) {
            return submitAsyncJob(processedPayload);
        }

        // Modo legacy síncrono — comportamiento histórico sin cambios.
        return aiProxyService.forward(processedPayload);
    }

    /**
     * F8 — Crea un job async, retorna 202 con requestId + statusUrl.
     */
    private ResponseEntity<JsonNode> submitAsyncJob(JsonNode payload) {
        User currentUser;
        try {
            currentUser = securityUtils.getCurrentAuthenticatedUser();
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String createdBy = currentUser.getId();
        String libraryApplicationId = null;
        try {
            if (currentUser.getProfile() != null && currentUser.getProfile().getApplication() != null) {
                libraryApplicationId = currentUser.getProfile().getApplication().getId();
            }
        } catch (Exception ignore) {
            // libraryApplicationId queda null — válido para el record async
        }

        String requestId = aiJobService.submitJob(payload, createdBy, libraryApplicationId);

        return accepted202(requestId);
    }

    /**
     * F8.6 — Variante multipart de {@link #submitAsyncJob}. Lee los bytes del
     * archivo AQUÍ (en el request thread) porque el {@link MultipartFile} es
     * request-scoped y no sobrevive al thread async; luego delega a
     * {@link AiJobService#submitMultipartJob} y responde 202 + requestId.
     */
    private ResponseEntity<JsonNode> submitAsyncMultipartJob(ObjectNode payload,
            java.util.Map<String, String> formFields, MultipartFile file) {
        User currentUser;
        try {
            currentUser = securityUtils.getCurrentAuthenticatedUser();
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String createdBy = currentUser.getId();
        String libraryApplicationId = null;
        try {
            if (currentUser.getProfile() != null && currentUser.getProfile().getApplication() != null) {
                libraryApplicationId = currentUser.getProfile().getApplication().getId();
            }
        } catch (Exception ignore) {
            // libraryApplicationId queda null — válido para el record async
        }

        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(objectMapper.createObjectNode().put("error", "Could not read uploaded file"));
        }
        String filename = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String contentType = file.getContentType();

        String requestId = aiJobService.submitMultipartJob(
                payload, formFields, fileBytes, filename, contentType, createdBy, libraryApplicationId);

        return accepted202(requestId);
    }

    /**
     * Construye la respuesta 202 estándar (success + requestId + statusUrl) usada
     * por ambos submits async (JSON y multipart F8.6).
     */
    private ResponseEntity<JsonNode> accepted202(String requestId) {
        ObjectNode data = objectMapper.createObjectNode();
        data.put("requestId", requestId);
        data.put("status", JobStatus.PENDING.name());
        data.put("statusUrl", "/api/v1/ai/proxy/status/" + requestId);
        data.put("createdAt", LocalDateTime.now().toString());

        ObjectNode body = objectMapper.createObjectNode();
        body.put("success", true);
        body.put("status", 202);
        body.set("data", data);

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .header("X-Request-Id", requestId)
                .header("Location", "/api/v1/ai/proxy/status/" + requestId)
                .body(body);
    }

    /**
     * F8 — Consulta el estado actual de un job async. Ownership: solo el
     * creator del job o un usuario con cross-org access (super-admin).
     * Si no encuentra o no tiene ownership, devuelve 404 (no 403, para no
     * filtrar la existencia del job).
     */
    @GetMapping(value = "/proxy/status/{requestId}")
    @CheckOrganizationActive
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<JsonNode> getJobStatus(@PathVariable String requestId) {
        Optional<TestCaseRequest> opt = aiJobService.findByRequestId(requestId);
        if (opt.isEmpty() || !canAccessJob(opt.get())) {
            return notFoundJob(requestId);
        }
        return ResponseEntity.ok()
                .header("X-Request-Id", requestId)
                .header("Cache-Control", "no-cache, max-age=2")
                .body(buildStatusBody(opt.get()));
    }

    /**
     * F8 — Cancela un job. Si está en estado terminal (COMPLETED/FAILED/CANCELLED)
     * retorna 409. Si el caller no tiene ownership, 404.
     */
    @DeleteMapping(value = "/proxy/{requestId}")
    @CheckOrganizationActive
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<JsonNode> cancelJob(@PathVariable String requestId) {
        Optional<TestCaseRequest> opt = aiJobService.findByRequestId(requestId);
        if (opt.isEmpty() || !canAccessJob(opt.get())) {
            return notFoundJob(requestId);
        }
        TestCaseRequest job = opt.get();
        JobStatus current = JobStatus.fromStringOrLegacy(job.getStatus());
        if (current.isTerminal()) {
            ObjectNode data = objectMapper.createObjectNode();
            data.put("requestId", requestId);
            data.put("status", current.name());
            data.put("errorMessage", "Job already in terminal state, cannot cancel");
            ObjectNode body = objectMapper.createObjectNode();
            body.put("success", false);
            body.put("status", 409);
            body.set("data", data);
            return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
        }

        boolean cancelled = aiJobService.cancelJob(requestId);
        if (!cancelled) {
            return notFoundJob(requestId);
        }

        ObjectNode data = objectMapper.createObjectNode();
        data.put("requestId", requestId);
        data.put("status", JobStatus.CANCELLED.name());
        data.put("cancelledAt", LocalDateTime.now().toString());

        ObjectNode body = objectMapper.createObjectNode();
        body.put("success", true);
        body.put("status", 200);
        body.set("data", data);
        return ResponseEntity.ok(body);
    }

    /**
     * Q4: el job es accesible si el usuario es su creador, o tiene cross-org
     * access (super-admin).
     */
    private boolean canAccessJob(TestCaseRequest job) {
        try {
            User user = securityUtils.getCurrentAuthenticatedUser();
            if (user != null && user.getId() != null && user.getId().equals(job.getCreatedBy())) {
                return true;
            }
        } catch (Exception ignore) {
            // continúa a verificar cross-org
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getDetails() instanceof SecurityUtils.AuthenticatedUserContext ctx
                && ctx.isCrossOrgAccess()) {
            return true;
        }
        return false;
    }

    private ResponseEntity<JsonNode> notFoundJob(String requestId) {
        ObjectNode data = objectMapper.createObjectNode();
        data.put("requestId", requestId);
        data.put("errorMessage", "Job not found");
        ObjectNode body = objectMapper.createObjectNode();
        body.put("success", false);
        body.put("status", 404);
        body.set("data", data);
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    /**
     * Construye el body de respuesta de status según el estado del job.
     * COMPLETED/FAILED/CANCELLED incluyen result o errorMessage.
     */
    private JsonNode buildStatusBody(TestCaseRequest job) {
        JobStatus status = JobStatus.fromStringOrLegacy(job.getStatus());

        ObjectNode data = objectMapper.createObjectNode();
        data.put("requestId", job.getRequestId());
        data.put("status", status.name());
        if (job.getCreatedAt() != null) {
            data.put("createdAt", job.getCreatedAt().toString());
        }
        if (job.getStartedAt() != null) {
            data.put("startedAt", job.getStartedAt().toString());
        }
        if (job.getCompletedAt() != null) {
            data.put("completedAt", job.getCompletedAt().toString());
        }
        if (job.getCancelledAt() != null) {
            data.put("cancelledAt", job.getCancelledAt().toString());
        }
        if (job.getExecutionTimeMs() != null) {
            data.put("executionTimeMs", job.getExecutionTimeMs());
        }
        // elapsedSeconds para UX cuando aún corre
        if (!status.isTerminal() && job.getStartedAt() != null) {
            long elapsed = Duration.between(job.getStartedAt(), LocalDateTime.now()).getSeconds();
            data.put("elapsedSeconds", elapsed);
        }

        boolean ok = (status == JobStatus.COMPLETED) || (status == JobStatus.RUNNING) || (status == JobStatus.PENDING);

        if (status == JobStatus.COMPLETED || status == JobStatus.CANCELLED) {
            JsonNode resultNode = tryParseJson(job.getOutput());
            if (resultNode != null) {
                // F8 fix — El output crudo de n8n NO contiene request_id en modo
                // async (la inyección del modo síncrono en AiProxyService.forward
                // no ocurre porque el @Async task no tiene SecurityContext). Sin
                // este request_id el frontend manda accept/reject/modify sin id y
                // el backend responde 404. El requestId del job ES el
                // test_case_requests.request_id que esas acciones necesitan.
                injectRequestId(resultNode, job.getRequestId());
                data.set("result", resultNode);
            }
        }
        if (status == JobStatus.FAILED || status == JobStatus.CANCELLED) {
            if (job.getError() != null && !job.getError().isBlank()) {
                data.put("errorMessage", job.getError());
            }
        }

        ObjectNode body = objectMapper.createObjectNode();
        body.put("success", ok);
        body.put("status", 200);
        body.set("data", data);
        return body;
    }

    /**
     * F8 fix — Inyecta el requestId del job dentro del result para que el
     * frontend lo recupere igual que en modo síncrono (AiProxyService.forward
     * lo inyecta en outputNode/body). Cubre las formas que entiende el
     * {@code extractParsedOutput} del frontend: objeto top-level, objeto
     * anidado bajo {@code output}, y el primer elemento si el result es array.
     */
    private void injectRequestId(JsonNode resultNode, String requestId) {
        if (resultNode == null || requestId == null) {
            return;
        }
        if (resultNode.isObject()) {
            ObjectNode obj = (ObjectNode) resultNode;
            obj.put("request_id", requestId);
            JsonNode output = obj.get("output");
            if (output != null && output.isObject()) {
                ((ObjectNode) output).put("request_id", requestId);
            }
        } else if (resultNode.isArray() && resultNode.size() > 0 && resultNode.get(0).isObject()) {
            ObjectNode first = (ObjectNode) resultNode.get(0);
            first.put("request_id", requestId);
            JsonNode output = first.get("output");
            if (output != null && output.isObject()) {
                ((ObjectNode) output).put("request_id", requestId);
            }
        }
    }

    private JsonNode tryParseJson(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readTree(json);
        } catch (Exception ex) {
            ObjectNode wrapper = objectMapper.createObjectNode();
            wrapper.put("data", json);
            return wrapper;
        }
    }

    /**
     * Procesa el payload para reemplazar el prompt si se proporciona un promptId.
     * Se procesa en dos casos:
     * 1. Si promptId está presente en el payload
     * 2. Si master es diferente de 0 y promptId existe
     * 
     * Cuando se procesa:
     * - Obtiene el description del prompt desde la BD usando promptId
     * - Reemplaza el valor de "prompt" con el description obtenido
     * - Elimina campos extra (promptId, master, etc.) que no deben enviarse al servicio
     * 
     * Si ninguna condición se cumple, retorna el payload sin cambios.
     */
    private JsonNode processPayloadWithPromptId(JsonNode payload) {
        // Validar si debe procesar: promptId existe O (master != 0)
        boolean hasPromptId = payload.has("promptId");
        boolean masterNotZero = payload.has("master") && payload.get("master").asInt() != 0;
        
        if (!hasPromptId) {
            return payload;
        }

        try {
            Long promptId = payload.get("promptId").asLong();
            String description = promptService.getDescriptionById(promptId);
            
            // Crear un nuevo objeto con solo los campos necesarios
            ObjectNode cleanedPayload = objectMapper.createObjectNode();
            
            // Copiar campos que deben conservarse
            if (payload.has("model")) {
                cleanedPayload.set("model", payload.get("model"));
            }
            if (payload.has("user_input")) {
                cleanedPayload.set("user_input", payload.get("user_input"));
            }
            
            // Establecer el prompt con el description obtenido
            cleanedPayload.put("prompt", description);
            
            // Copiar otros campos que podrían ser necesarios (excluyendo master, promptId y prompt original)
            payload.fields().forEachRemaining(entry -> {
                String fieldName = entry.getKey();
                if (!fieldName.equals("promptId") && !fieldName.equals("master") && 
                    !fieldName.equals("prompt") && !fieldName.equals("model") && 
                    !fieldName.equals("user_input")) {
                    cleanedPayload.set(fieldName, entry.getValue());
                }
            });
            
            if (masterNotZero) {
                System.out.println("[AiProxyController] Processing payload with master != 0 and promptId: " + promptId);
            }
            
            return cleanedPayload;
        } catch (Exception ex) {
            // Si hay error al procesar promptId, reenviar el payload original
            System.err.println("[AiProxyController] Error processing promptId: " + ex.getMessage());
            ex.printStackTrace();
            return payload;
        }
    }

    // Multipart variant: receives file and payload, forwards as multipart to n8n (no base64)
    @PostMapping(value = "/proxy", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @CheckOrganizationActive
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<JsonNode> proxyWithFile(
            @RequestParam(required = false) java.util.Map<String, String> formFields,
            @RequestPart(value = "payload", required = false) String payloadPart,
            @RequestPart("file") MultipartFile file
    ) throws Exception {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String originalLower = original.toLowerCase();
        // Mantener validación similar a /upload si aplica (permitir pdf/txt; si se requiere más, ajustar)
        if (!(originalLower.endsWith(".pdf") || originalLower.endsWith(".txt"))) {
            return ResponseEntity.unprocessableEntity().build();
        }

        java.util.Map<String, String> normalizedFields = new java.util.LinkedHashMap<>();
        if (formFields != null && !formFields.isEmpty()) {
            normalizedFields.putAll(formFields);
        }
        normalizedFields.remove("file");

        ObjectNode root = objectMapper.createObjectNode();
        String payloadRaw;
        if (StringUtils.hasText(payloadPart)) {
            payloadRaw = payloadPart;
            normalizedFields.remove("payload");
        } else {
            payloadRaw = normalizedFields.remove("payload");
        }
        if (StringUtils.hasText(payloadRaw)) {
            try {
                JsonNode node = objectMapper.readTree(payloadRaw);
                if (node != null && node.isObject()) {
                    root.setAll((ObjectNode) node);
                }
            } catch (Exception ignore) {
                root.put("payload", payloadRaw);
            }
        }

        for (java.util.Map.Entry<String, String> entry : normalizedFields.entrySet()) {
            root.put(entry.getKey(), entry.getValue());
        }

        // Validación específica: si llega promptId, obtener descripción y actualizar prompt
        boolean promptWasUpdated = false;
        
        if (root.has("promptId")) {
            Long promptId = root.get("promptId").asLong();       
            
            if (promptId > 0) {
                try {
                    String description = promptService.getDescriptionById(promptId);
                    if (StringUtils.hasText(description)) {
                        root.put("prompt", description);
                        promptWasUpdated = true;                        
                    }
                } catch (Exception ex) {                   
                    ex.printStackTrace();
                }
            }
        }

        // Si el prompt fue actualizado, remover promptId de ambos: root y normalizedFields
        if (promptWasUpdated && root.has("promptId")) {
            ((ObjectNode) root).remove("promptId");
            normalizedFields.remove("promptId");
            // Actualizar normalizedFields con el prompt actualizado
            normalizedFields.put("prompt", root.get("prompt").asText());
        } 

        JsonNode processedPayload = processPayloadWithPromptId(root);

        // Opción 2 (flag OFF por defecto): extraer el texto del archivo en el backend
        // (Tika) y rutear por el path JSON, en vez de enviar el binario a n8n. Resuelve
        // la generación con archivo (PDF/TXT) sin depender del Switch/Extract de n8n.
        if (fileExtractEnabled) {
            return submitWithExtractedText((ObjectNode) processedPayload, file);
        }

        // F8.6: en modo async el multipart sigue el mismo patrón que el JSON —
        // 202 + requestId y polling — para evitar el timeout fijo de 45s del Azure
        // SWA Linked Backend en generaciones largas con archivo (BUG-04 / PLAN-F8).
        if (asyncEnabled) {
            return submitAsyncMultipartJob((ObjectNode) processedPayload, normalizedFields, file);
        }

        // Modo legacy síncrono — comportamiento histórico sin cambios.
        // Reenviar a n8n como multipart/form-data incluyendo el objeto file
        return aiProxyService.forwardMultipart((ObjectNode) processedPayload, normalizedFields, file);
    }

    /**
     * Opción 2 — Extrae el texto del archivo (Tika) y rutea por el path JSON (async si
     * {@code ai.proxy.async-enabled}, si no síncrono). El texto extraído va en
     * {@code user_input} (replicando lo que hacía la rama de archivo de n8n:
     * texto_del_archivo + user_input del usuario) y en {@code file_text} (para el record).
     * Si no se puede extraer texto (p.ej. PDF escaneado), responde 422 con mensaje claro
     * en vez de un "éxito vacío" silencioso.
     */
    private ResponseEntity<JsonNode> submitWithExtractedText(ObjectNode payload, MultipartFile file) throws Exception {
        String filename = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        com.sqai.strategies.service.FileParsingService.ParsedDocument parsed;
        try (java.io.InputStream in = file.getInputStream()) {
            parsed = fileParsingService.parseByExtension(in, filename);
        }

        if (parsed == null || !"OK".equals(parsed.status)
                || parsed.normalizedContent == null || parsed.normalizedContent.isBlank()) {
            String detail = (parsed != null && parsed.normalizedContent != null)
                    ? parsed.normalizedContent
                    : "No se pudo extraer texto del archivo";
            return ResponseEntity.unprocessableEntity()
                    .body(objectMapper.createObjectNode()
                            .put("error", "No se pudo extraer texto del archivo (¿PDF escaneado o vacío?)")
                            .put("details", detail));
        }

        String extracted = parsed.normalizedContent.trim();
        String existingUserInput = (payload.has("user_input") && !payload.get("user_input").isNull())
                ? payload.get("user_input").asText("") : "";
        String mergedUserInput = existingUserInput.isBlank()
                ? extracted
                : extracted + "\n\n" + existingUserInput;
        payload.put("user_input", mergedUserInput);
        payload.put("file_text", extracted);

        // Mismo path que el proxy JSON: async (202+polling) o síncrono inline.
        if (asyncEnabled) {
            return submitAsyncJob(payload);
        }
        return aiProxyService.forward(payload);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @CheckOrganizationActive
    @RequirePermission(Permission.TEST_CASE_GENERATOR_PROCESS)
    public ResponseEntity<FileUploadResponseDTO> upload(@RequestParam("file") MultipartFile file) throws Exception {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        // Opcional: restringir a PDF/TXT como en Laravel
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename().toLowerCase();
        if (!(original.endsWith(".pdf") || original.endsWith(".txt"))) {
            return ResponseEntity.unprocessableEntity().build();
        }

        FileStorageService.StoredFile stored = fileStorageService.store(file);

        String publicUrl = ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/public/uploads/")
                .path(stored.getStoredFilename())
                .toUriString();

        FileUploadResponseDTO resp = new FileUploadResponseDTO(
                publicUrl,
                stored.getOriginalFilename(),
                stored.getExtension(),
                stored.getSize()
        );

        return ResponseEntity.ok(resp);
    }

    @GetMapping("/health")
    public ResponseEntity<JsonNode> health() {
        ObjectNode node = com.fasterxml.jackson.databind.json.JsonMapper.builder().build().createObjectNode();
        node.put("status", "ok");
        return ResponseEntity.ok(node);
    }
}
