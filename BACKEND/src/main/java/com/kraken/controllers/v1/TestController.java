// package com.kraken.controllers.v1;

// import com.fasterxml.jackson.databind.JsonNode;
// import com.fasterxml.jackson.databind.ObjectMapper;
// import com.kraken.core.engine.EngineExecutor;
// import com.kraken.models.User;
// import com.kraken.utilities.SecurityUtils;

// import org.slf4j.Logger;
// import org.slf4j.LoggerFactory;
// import org.springframework.core.io.Resource;
// import org.springframework.core.io.FileSystemResource;
// import org.springframework.http.*;
// import org.springframework.web.bind.annotation.*;
// import org.springframework.web.client.RestTemplate;
// import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// import java.io.File;
// import java.io.IOException;
// import java.nio.ByteBuffer;
// import java.nio.channels.FileChannel;
// import java.nio.file.*;
// import java.util.*;
// import java.util.concurrent.ExecutorService;
// import java.util.concurrent.Executors;
// import java.lang.reflect.Method;
// import io.cucumber.java.en.Given;
// import io.cucumber.java.en.When;
// import io.cucumber.java.en.Then;
// import io.cucumber.java.en.And;

// @RestController
// @RequestMapping("/api/v1/tests")
// public class TestController {
//     private static final Logger logger = LoggerFactory.getLogger(TestController.class);
//     private static final String OPENAI_API_KEY = "YOUR_OPENAI_API_KEY_HERE";
//     private static final String ORG_ID = "org-YwL0Rw4MAuUau2M2W435MDe4";
//     private static final String DEFAULT_MODEL = "gpt-4o";
//     private static final Path STEPS_FILE_PATH = Paths.get("/app/features/WebTest.java");
//     private static final String FEATURES_FOLDER = "/app/features";
//     private static final Map<String, TestInfo> scoreboard = new HashMap<>();
//     private final EngineExecutor engineExecutor;
//     private static int appCounter = 0;

//     // private final SecurityUtils securityUtils;
//     public TestController() {
//         this.engineExecutor = new EngineExecutor();
//         appCounter++;
//         logger.info("TestController iniciado. Veces que se inicia la appCounter = {}", appCounter);
//     }

//     @GetMapping
//     public List<TestInfo> getAllTests() {
//         List<String> featureNames = scanFeaturesFromFilesystem(FEATURES_FOLDER);
//         for (String feature : featureNames) {
//             scoreboard.putIfAbsent(feature, new TestInfo(feature, 0, 0, 0));
//         }
//         List<TestInfo> result = new ArrayList<>();
//         for (String feat : featureNames) {
//             result.add(scoreboard.get(feat));
//         }
//         return result;
//     }

//     @GetMapping("/report")
// public ResponseEntity<Resource> getHtmlReport() {
//     File reportFile = new File("/app/logs/overview-features.html");

//     if (!reportFile.exists()) {
//         return ResponseEntity.status(HttpStatus.NOT_FOUND)
//                 .body(null);
//     }

//     Resource resource = new FileSystemResource(reportFile);

//     return ResponseEntity.ok()
//             .contentType(MediaType.TEXT_HTML)
//             .body(resource);
// }

// @GetMapping("/report/{testName}")
// public ResponseEntity<Resource> getHtmlReportByTest(@PathVariable String testName) {
//     if (testName.endsWith(".feature")) {
//         testName = testName.substring(0, testName.length() - 8);
//     }

//     File reportFile = new File("/app/logs/" + testName + "/report.html");

//     if (!reportFile.exists()) {
//         return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
//     }

//     Resource resource = new FileSystemResource(reportFile);

//     return ResponseEntity.ok()
//             .contentType(MediaType.TEXT_HTML)
//             .body(resource);
// }

//     @GetMapping("/logs")
//     public ResponseEntity<String> getTestLogs(@RequestParam String testName) {
//         if (testName.endsWith(".feature")) {
//             testName = testName.substring(0, testName.length() - 8);
//         }
//         String logsPath = "/app/logs/" + testName + ".log";
//         Path logsFile = Paths.get(logsPath);
//         if (!Files.exists(logsFile)) {
//             return ResponseEntity.ok("No hay logs para este test o no se encontró el archivo.");
//         }
//         try {
//             String content = Files.readString(logsFile);
//             return ResponseEntity.ok(content);
//         } catch (Exception e) {
//             return ResponseEntity.status(500).body("Error leyendo logs: " + e.getMessage());
//         }
//     }

//     @GetMapping("/steps")
//     public ResponseEntity<List<StepDefinition>> getStepsFromAnnotations() {
//         List<StepDefinition> steps = new ArrayList<>();
    
//         try {
//             Class<?> clazz = Class.forName("com.kraken.tests.WebTest");
//             for (Method method : clazz.getDeclaredMethods()) {
//                 if (method.isAnnotationPresent(Given.class)) {
//                     steps.add(new StepDefinition("Given", method.getAnnotation(Given.class).value()));
//                 }
//                 if (method.isAnnotationPresent(When.class)) {
//                     steps.add(new StepDefinition("When", method.getAnnotation(When.class).value()));
//                 }
//                 if (method.isAnnotationPresent(Then.class)) {
//                     steps.add(new StepDefinition("Then", method.getAnnotation(Then.class).value()));
//                 }
//                 if (method.isAnnotationPresent(And.class)) {
//                     steps.add(new StepDefinition("And", method.getAnnotation(And.class).value()));
//                 }
//             }
//         } catch (ClassNotFoundException e) {
//             logger.error("❌ Clase WebTest no encontrada", e);
//             return ResponseEntity.status(500).body(List.of());
//         }
    
//         return ResponseEntity.ok(steps);
//     }
    


//     /**
//      * SSE endpoint para enviar logs en tiempo real.
//      * Llamar con /api/tests/logs/stream?testName=...
//      */
//     @GetMapping(value = "/logs/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
//     public SseEmitter streamLogs(@RequestParam String testName) {
//         if (testName.endsWith(".feature")) {
//             testName = testName.substring(0, testName.length() - 8);
//         }
    
//         Path logsFile = Paths.get("/app/logs/" + testName + "/execution.log");
//         SseEmitter emitter = new SseEmitter(0L);
//         ExecutorService executor = Executors.newSingleThreadExecutor();
    
//         executor.submit(() -> {
//             long lastSize = 0;
//             try {
//                 // 🔁 Esperar hasta 10 segundos si el archivo no existe
//                 int retries = 10;
//                 while (retries-- > 0 && !Files.exists(logsFile)) {
//                     emitter.send(SseEmitter.event().data("⏳ Esperando generación del archivo de logs...\n"));
//                     Thread.sleep(1000);
//                 }
    
//                 if (!Files.exists(logsFile)) {
//                     emitter.send(SseEmitter.event().data("❌ No hay logs para este test o no se encontró el archivo.\n"));
//                     emitter.complete();
//                     return;
//                 }
    
//                 while (true) {
//                     if (!Files.exists(logsFile)) {
//                         emitter.send(SseEmitter.event().data("⚠️ Archivo de logs eliminado.\n"));
//                         emitter.complete();
//                         return;
//                     }
    
//                     long fileSize = Files.size(logsFile);
//                     if (fileSize > lastSize) {
//                         byte[] newData = readNewBytes(logsFile, lastSize, fileSize);
//                         String lines = new String(newData);
//                         emitter.send(SseEmitter.event().data(lines));
//                         lastSize = fileSize;
//                     }
    
//                     Thread.sleep(1000);
//                 }
//             } catch (IOException ex) {
//                 try {
//                     emitter.send(SseEmitter.event().data("❌ Error leyendo logs: " + ex.getMessage() + "\n"));
//                 } catch (IOException ignored) {}
//                 emitter.completeWithError(ex);
//             } catch (InterruptedException ex) {
//                 Thread.currentThread().interrupt();
//                 emitter.complete();
//             } finally {
//                 executor.shutdown();
//             }
//         });
    
//         return emitter;
//     }    

//     private byte[] readNewBytes(Path path, long start, long end) throws IOException {
//         try (FileChannel fc = FileChannel.open(path, StandardOpenOption.READ)) {
//             fc.position(start);
//             long size = end - start;
//             byte[] data = new byte[(int) size];
//             fc.read(ByteBuffer.wrap(data));
//             return data;
//         }
//     }

//     @PostMapping("/execute")
//     public ResponseEntity<String> executeTest(@RequestParam String testName) {
//         scoreboard.putIfAbsent(testName, new TestInfo(testName, 0, 0, 0));
//         String executionId = UUID.randomUUID().toString();
//         User user = securityUtils.getCurrentAuthenticatedUser();
//         boolean success;
    
//         try {
//             success = engineExecutor.executeTestAndReturn(testName);
//         } catch (Exception e) {
//             e.printStackTrace();
//             logger.error("❌ Error ejecutando test '{}': {}", testName, e.getMessage(), e);
    
//             TestInfo info = scoreboard.get(testName);
//             info.fail++;
//             info.total++;
//             return ResponseEntity.status(500).body("Error ejecutando test: " + e.getMessage());
//         }
    
//         TestInfo info = scoreboard.get(testName);
//         if (success) {
//             info.ok++;
//         } else {
//             info.fail++;
//         }
//         info.total++;
    
//         return ResponseEntity.ok("Test '" + testName + "' ejecutado correctamente.");
//     }    

//     @PostMapping("/create")
//     public ResponseEntity<String> createFeature(@RequestBody CreateFeatureRequest req) {
//         if (req.getFeatureName() == null || req.getFeatureName().trim().isEmpty()) {
//             return ResponseEntity.badRequest().body("featureName vacío o nulo.");
//         }
//         String fileName = req.getFeatureName().trim();
//         if (!fileName.endsWith(".feature")) {
//             fileName += ".feature";
//         }
//         try {
//             Files.createDirectories(Paths.get(FEATURES_FOLDER));
    
//             Path featurePath = Paths.get(FEATURES_FOLDER, fileName);
//             Files.writeString(featurePath, req.getContent());
    
//             logger.info("✅ Archivo .feature guardado: {}", featurePath);
//             scoreboard.putIfAbsent(fileName, new TestInfo(fileName, 0, 0, 0));
//             return ResponseEntity.ok("Archivo " + fileName + " creado correctamente.");
//         } catch (IOException e) {
//             logger.error("❌ No se pudo guardar el archivo .feature: {}", e.getMessage());
//             return ResponseEntity.status(500).body("No se pudo guardar el .feature: " + e.getMessage());
//         }
//     }


//     @DeleteMapping("/delete")
// public ResponseEntity<String> deleteTestCase(@RequestParam String testName) {
//     if (!testName.endsWith(".feature")) {
//         testName += ".feature";
//     }

//     Path featurePath = Paths.get(FEATURES_FOLDER, testName);

//     if (!Files.exists(featurePath)) {
//         return ResponseEntity.status(HttpStatus.NOT_FOUND)
//                 .body("El caso de prueba " + testName + " no existe o ya fue eliminado.");
//     }

//     try {
//         Files.delete(featurePath);
//         scoreboard.remove(testName);

//         logger.info("Archivo {} eliminado correctamente.", testName);
//         return ResponseEntity.ok("Caso de prueba '" + testName + "' eliminado exitosamente.");
//     } catch (IOException e) {
//         logger.error("Error eliminando archivo: {}", testName, e);
//         return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
//                 .body("No se pudo eliminar el archivo: " + e.getMessage());
//     }
// }

//     @PostMapping("/chat")
//     public ResponseEntity<Map<String, String>> chatWithOpenAI(@RequestBody ChatRequest request) {
//         if (OPENAI_API_KEY == null || OPENAI_API_KEY.isEmpty()) {
//             return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
//                     .body(Collections.singletonMap("error", "OpenAI API Key no configurada."));
//         }
//         String stepsContent;
//         try {
//             if (!Files.exists(STEPS_FILE_PATH)) {
//                 stepsContent = "WARNING: No se encontró el archivo con definiciones de steps.";
//             } else {
//                 stepsContent = Files.readString(STEPS_FILE_PATH);
//             }
//         } catch (IOException e) {
//             stepsContent = "WARNING: Error leyendo archivo de steps: " + e.getMessage();
//         }
//         RestTemplate restTemplate = new RestTemplate();
//         HttpHeaders headers = new HttpHeaders();
//         headers.setBearerAuth(OPENAI_API_KEY);
//         headers.setContentType(MediaType.APPLICATION_JSON);
//         if (ORG_ID != null && !ORG_ID.isEmpty()) {
//             headers.set("OpenAI-Organization", ORG_ID);
//         }
//         Map<String, Object> body = new HashMap<>();
//         body.put("model", DEFAULT_MODEL);
//         body.put("temperature", 0.7);
//         List<Map<String, String>> messages = new ArrayList<>();
//         String systemPrompt = "Eres un generador de features en formato JSON.\n\n"
//                 + "Debes usar exclusivamente estos Steps de Cucumber (Java) que te proporciono a continuación (no inventes otros):\n\n"
//                 + "### CONTENIDO DE WebTest.java ###\n"
//                 + stepsContent
//                 + "\n### FIN DEL CONTENIDO ###\n\n"
//                 + "INSTRUCCIONES FINALES:\n"
//                 + "- Devuelve únicamente JSON con la siguiente estructura exacta:\n\n"
//                 + "{\n"
//                 + "  \"feature\": \"<NombreDelFeature>\",\n"
//                 + "  \"scenario\": \"<NombreDelScenario>\",\n"
//                 + "  \"steps\": [\n"
//                 + "    { \"type\": \"Given\", \"description\": \"...\" },\n"
//                 + "    { \"type\": \"When\", \"description\": \"...\" },\n"
//                 + "    { \"type\": \"Then\", \"description\": \"...\" }\n"
//                 + "  ]\n"
//                 + "}\n\n"
//                 + "- La propiedad \"type\" puede ser: Given, When, Then, And.\n"
//                 + "- La propiedad \"description\" es el texto del step, tal como sale en WebTest.java (sin inventar).\n"
//                 + "- No incluyas la propiedad \"step\".\n"
//                 + "- No agregues texto adicional fuera del JSON.\n"
//                 + "- No incluyas \"```json\" ni \"```\".\n\n"
//                 + "- **El campo \"feature\" no debe contener espacios; usa guiones_bajos en su lugar.**\n";
//         if (request.getExistingFeature() != null && !request.getExistingFeature().isEmpty()) {
//             systemPrompt += "\n=== Feature Actual (Contexto) ===\n"
//                     + request.getExistingFeature()
//                     + "\n=== Fin del Feature Actual ===\n"
//                     + "Favor de ajustar/añadir pasos sin destruir la intención previa.\n";
//         }
//         messages.add(Map.of("role", "system", "content", systemPrompt));
//         messages.add(Map.of("role", "user", "content", request.getPrompt()));
//         body.put("messages", messages);
//         String url = "https://api.openai.com/v1/chat/completions";
//         try {
//             HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(body, headers);
//             ResponseEntity<String> response = restTemplate.postForEntity(url, requestEntity, String.class);
//             if (!response.getStatusCode().is2xxSuccessful()) {
//                 return ResponseEntity.status(response.getStatusCode())
//                         .body(Collections.singletonMap("error", "OpenAI error: " + response.getBody()));
//             }
//             ObjectMapper om = new ObjectMapper();
//             JsonNode root = om.readTree(response.getBody());
//             JsonNode choices = root.get("choices");
//             String assistantReply = null;
//             if (choices != null && choices.isArray() && choices.size() > 0) {
//                 JsonNode firstChoice = choices.get(0);
//                 JsonNode msgNode = firstChoice.get("message");
//                 if (msgNode != null && msgNode.has("content")) {
//                     assistantReply = msgNode.get("content").asText();
//                 }
//             }
//             if (assistantReply == null) {
//                 assistantReply = "No se obtuvo respuesta.";
//             }
//             Map<String, String> result = new HashMap<>();
//             result.put("suggestion", assistantReply);
//             return ResponseEntity.ok(result);
//         } catch (Exception e) {
//             return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
//                     .body(Collections.singletonMap("error", "Error integrando con OpenAI: " + e.getMessage()));
//         }
//     }

//     @GetMapping("/read")
//     public ResponseEntity<ReadFeatureResponse> readFeature(@RequestParam String testName) {
//         if (!testName.endsWith(".feature")) {
//             testName += ".feature";
//         }
//         Path featurePath = Paths.get(FEATURES_FOLDER, testName);
//         if (!Files.exists(featurePath)) {
//             return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
//         }
//         try {
//             List<String> lines = Files.readAllLines(featurePath);
//             String featureTitle = "";
//             String scenarioTitle = "";
//             List<StepDefinition> steps = new ArrayList<>();
//             for (String line : lines) {
//                 String trimmed = line.trim();
//                 if (trimmed.startsWith("Feature:")) {
//                     featureTitle = trimmed.substring("Feature:".length()).trim();
//                 } else if (trimmed.startsWith("Scenario:")) {
//                     scenarioTitle = trimmed.substring("Scenario:".length()).trim();
//                 } else {
//                     String[] possibleStepWords = {"Given ", "When ", "Then ", "And "};
//                     for (String sw : possibleStepWords) {
//                         if (trimmed.startsWith(sw)) {
//                             String stepType = sw.trim();
//                             String stepDescription = trimmed.substring(sw.length()).trim();
//                             steps.add(new StepDefinition(stepType, stepDescription));
//                             break;
//                         }
//                     }
//                 }
//             }
//             ReadFeatureResponse resp = new ReadFeatureResponse();
//             resp.setFeatureTitle(featureTitle.isEmpty() ? testName : featureTitle);
//             resp.setScenarioTitle(scenarioTitle.isEmpty() ? "Escenario principal" : scenarioTitle);
//             resp.setSteps(steps);
//             return ResponseEntity.ok(resp);
//         } catch (IOException e) {
//             return ResponseEntity.status(500).build();
//         }
//     }

//     @PostMapping("/update")
//     public ResponseEntity<String> updateFeature(@RequestBody CreateFeatureRequest req) {
//         if (req.getFeatureName() == null || req.getFeatureName().trim().isEmpty()) {
//             return ResponseEntity.badRequest().body("featureName vacío o nulo.");
//         }
//         String fileName = req.getFeatureName().trim();
//         if (!fileName.endsWith(".feature")) {
//             fileName += ".feature";
//         }
//         Path featurePath = Paths.get(FEATURES_FOLDER, fileName);
//         try {
//             Files.writeString(featurePath, req.getContent());
//         } catch (IOException e) {
//             return ResponseEntity.status(500).body("No se pudo actualizar el .feature: " + e.getMessage());
//         }
//         scoreboard.putIfAbsent(fileName, new TestInfo(fileName, 0, 0, 0));
//         return ResponseEntity.ok("Archivo " + fileName + " actualizado correctamente.");
//     }

//     private List<String> scanFeaturesFromFilesystem(String folderPath) {
//         List<String> names = new ArrayList<>();
//         try {
//             Path basePath = Paths.get(folderPath);
//             if (!Files.isDirectory(basePath)) {
//                 return names;
//             }
//             try (DirectoryStream<Path> stream = Files.newDirectoryStream(basePath, "*.feature")) {
//                 for (Path entry : stream) {
//                     if (Files.isRegularFile(entry)) {
//                         names.add(entry.getFileName().toString());
//                     }
//                 }
//             }
//         } catch (Exception e) {
//         }
//         return names;
//     }

//     public static class TestInfo {
//         public String name;
//         public int ok;
//         public int fail;
//         public int total;

//         public TestInfo(String name, int ok, int fail, int total) {
//             this.name = name;
//             this.ok = ok;
//             this.fail = fail;
//             this.total = total;
//         }
//     }

//     public static class CreateFeatureRequest {
//         private String featureName;
//         private String content;

//         public String getFeatureName() {
//             return featureName;
//         }

//         public void setFeatureName(String featureName) {
//             this.featureName = featureName;
//         }

//         public String getContent() {
//             return content;
//         }

//         public void setContent(String content) {
//             this.content = content;
//         }
//     }

//     public static class ChatRequest {
//         private String prompt;
//         private String existingFeature;

//         public String getPrompt() {
//             return prompt;
//         }

//         public void setPrompt(String prompt) {
//             this.prompt = prompt;
//         }

//         public String getExistingFeature() {
//             return existingFeature;
//         }

//         public void setExistingFeature(String existingFeature) {
//             this.existingFeature = existingFeature;
//         }
//     }

//     public static class ReadFeatureResponse {
//         private String featureTitle;
//         private String scenarioTitle;
//         private List<StepDefinition> steps;

//         public String getFeatureTitle() {
//             return featureTitle;
//         }

//         public void setFeatureTitle(String featureTitle) {
//             this.featureTitle = featureTitle;
//         }

//         public String getScenarioTitle() {
//             return scenarioTitle;
//         }

//         public void setScenarioTitle(String scenarioTitle) {
//             this.scenarioTitle = scenarioTitle;
//         }

//         public List<StepDefinition> getSteps() {
//             return steps;
//         }

//         public void setSteps(List<StepDefinition> steps) {
//             this.steps = steps;
//         }
//     }

//     public static class StepDefinition {
//         private String type;
//         private String description;

//         public StepDefinition() {
//         }

//         public StepDefinition(String type, String description) {
//             this.type = type;
//             this.description = description;
//         }

//         public String getType() {
//             return type;
//         }

//         public void setType(String type) {
//             this.type = type;
//         }

//         public String getDescription() {
//             return description;
//         }

//         public void setDescription(String description) {
//             this.description = description;
//         }
//     }
// }