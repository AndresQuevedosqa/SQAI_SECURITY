package com.performance.scriptsPerformance.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.performance.scriptsPerformance.dto.JmeterExportDto;
import com.performance.scriptsPerformance.dto.JmeterExtractorDto;
import com.performance.scriptsPerformance.dto.JmeterHttpSamplerDto;
import com.performance.scriptsPerformance.dto.JmeterTestPlanDto;
import com.performance.scriptsPerformance.entity.PerformanceExecution;
import com.performance.scriptsPerformance.entity.PerformanceExecutionJmeterExport;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.entity.PerformanceScriptAuth;
import com.performance.scriptsPerformance.entity.PerformanceScriptHttpConfig;
import com.performance.scriptsPerformance.entity.PerformanceScriptProxy;
import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import com.performance.scriptsPerformance.entity.PerformanceScriptVariable;
import com.performance.scriptsPerformance.enums.AuthType;
import com.performance.scriptsPerformance.enums.ExecutionStatus;
import com.performance.scriptsPerformance.exception.ExecutionNotFoundException;
import com.performance.scriptsPerformance.exception.ScriptNotFoundException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceExecutionJmeterExportRepository;
import com.performance.scriptsPerformance.repository.PerformanceExecutionRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptAuthRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptHttpConfigRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptProxyRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptVariableRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Servicio para exportar ejecuciones a formato JMeter (.jmx).
 * Cubre:
 * - Construccion de TestPlan a partir de execution + script + steps + auth + proxy + httpConfig
 * - Conversion a XML JMX valido
 * - Persistencia en performance_execution_jmeter_export
 * - Descarga de contenido JMX
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceJmeterExportService {

    private static final Pattern SECRET_PATTERN = Pattern.compile("\\$\\{secret:([^}]+)}");

    private final PerformanceExecutionRepository executionRepository;
    private final PerformanceExecutionJmeterExportRepository jmeterExportRepository;
    private final PerformanceScriptRepository scriptRepository;
    private final PerformanceScriptStepRepository stepRepository;
    private final PerformanceScriptAuthRepository authRepository;
    private final PerformanceScriptProxyRepository proxyRepository;
    private final PerformanceScriptHttpConfigRepository httpConfigRepository;
    private final PerformanceScriptVariableRepository variableRepository;
    private final PerformanceEnvironmentService environmentService;
    private final PerformanceSecretService secretService;
    private final ObjectMapper objectMapper;

    /**
     * Construye objeto TestPlan para exportar a JMX.
     */
    @Transactional(readOnly = true)
    public JmeterTestPlanDto generateJmeterTestPlan(String executionId, String organizationId) {
        PerformanceExecution execution = getExecutionOrThrow(executionId, organizationId);

        if (execution.getStatus() != ExecutionStatus.COMPLETADA) {
            throw new IllegalStateException("La ejecucion debe estar COMPLETADA para exportar a JMX");
        }

        PerformanceScript script = scriptRepository.findActiveById(execution.getScriptId())
            .orElseThrow(() -> new ScriptNotFoundException(execution.getScriptId()));

        if (!organizationId.equals(script.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(organizationId, script.getId());
        }


        PerformanceScriptAuth auth = authRepository.findByScriptId(script.getId()).orElse(null);
        PerformanceScriptProxy proxy = proxyRepository.findByScriptId(script.getId()).orElse(null);
        PerformanceScriptHttpConfig httpConfig = httpConfigRepository.findByScriptId(script.getId()).orElse(null);
        List<PerformanceScriptStep> steps = stepRepository.findEnabledStepsByScriptId(organizationId, script.getId());

        List<String> warnings = new ArrayList<>();
        List<JmeterHttpSamplerDto> samplers = buildSamplers(steps, script, organizationId, httpConfig, warnings);

        if (samplers.isEmpty()) {
            throw new IllegalStateException("No hay steps exportables para JMeter (DELETE es omitido por RN-04)");
        }

        return JmeterTestPlanDto.builder()
            .executionId(executionId)
            .scriptId(script.getId())
            .scriptName(script.getName())
            .users(resolveUsers(execution.getExecutionMode()))
            .rampUpSeconds(resolveRampUp(execution.getExecutionMode()))
            .durationSeconds(resolveDuration(execution.getExecutionMode()))
            .baseUrl(extractBaseUrl(script.getUrl()))
            .authHeaders(resolveAuthHeaders(auth))
            .proxySettings(resolveProxySettings(proxy))
            .warnings(warnings)
            .samplers(samplers)
            .build();
    }

    /**
     * Convierte TestPlan a XML JMX valido para JMeter.
     */
    public String convertToJmxXml(JmeterTestPlanDto testPlan) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<jmeterTestPlan version=\"1.2\" properties=\"5.0\" jmeter=\"5.6.3\">\n");
        sb.append("  <hashTree>\n");

        // TestPlan root
        sb.append("    <TestPlan guiclass=\"TestPlanGui\" testclass=\"TestPlan\" testname=\"")
            .append(xml(testPlan.getScriptName()))
            .append("\" enabled=\"true\">\n");
        sb.append("      <stringProp name=\"TestPlan.comments\">Generated by SQAI</stringProp>\n");
        sb.append("      <boolProp name=\"TestPlan.functional_mode\">false</boolProp>\n");
        sb.append("      <boolProp name=\"TestPlan.tearDown_on_shutdown\">true</boolProp>\n");
        sb.append("      <boolProp name=\"TestPlan.serialize_threadgroups\">false</boolProp>\n");
        // Exportar variables globales definidas por el usuario
        sb.append("      <elementProp name=\"TestPlan.user_defined_variables\" elementType=\"Arguments\" guiclass=\"ArgumentsPanel\" testclass=\"Arguments\" testname=\"User Defined Variables\" enabled=\"true\">\n");
        sb.append("        <collectionProp name=\"Arguments.arguments\">\n");
        // Ejemplo: url_base, etc. Aquí deberías iterar variables globales reales
        sb.append("          <elementProp name=\"url_base\" elementType=\"Argument\">\n");
        sb.append("            <stringProp name=\"Argument.name\">url_base</stringProp>\n");
        sb.append("            <stringProp name=\"Argument.value\">https://restful-booker.herokuapp.com</stringProp>\n");
        sb.append("          </elementProp>\n");
        sb.append("        </collectionProp>\n");
        sb.append("      </elementProp>\n");
        sb.append("    </TestPlan>\n");
        sb.append("    <hashTree>\n");

        // Thread Group con LoopController
        sb.append("      <ThreadGroup guiclass=\"ThreadGroupGui\" testclass=\"ThreadGroup\" testname=\"Thread Group\" enabled=\"true\">\n");
        sb.append("        <stringProp name=\"ThreadGroup.on_sample_error\">continue</stringProp>\n");
        sb.append("        <elementProp name=\"ThreadGroup.main_controller\" elementType=\"LoopController\" guiclass=\"LoopControlPanel\" testclass=\"LoopController\" testname=\"Loop Controller\" enabled=\"true\">\n");
        sb.append("          <boolProp name=\"LoopController.continue_forever\">false</boolProp>\n");
        sb.append("          <intProp name=\"LoopController.loops\">1</intProp>\n");
        sb.append("        </elementProp>\n");
        sb.append("        <stringProp name=\"ThreadGroup.num_threads\">")
            .append(testPlan.getUsers())
            .append("</stringProp>\n");
        sb.append("        <stringProp name=\"ThreadGroup.ramp_time\">")
            .append(testPlan.getRampUpSeconds())
            .append("</stringProp>\n");
        sb.append("        <boolProp name=\"ThreadGroup.scheduler\">true</boolProp>\n");
        sb.append("        <stringProp name=\"ThreadGroup.duration\">")
            .append(testPlan.getDurationSeconds())
            .append("</stringProp>\n");
        sb.append("        <stringProp name=\"ThreadGroup.delay\">0</stringProp>\n");
        sb.append("        <boolProp name=\"ThreadGroup.same_user_on_next_iteration\">true</boolProp>\n");
        sb.append("      </ThreadGroup>\n");
        sb.append("      <hashTree>\n");

        // HeaderManager global por auth
        if (testPlan.getAuthHeaders() != null && !testPlan.getAuthHeaders().isEmpty()) {
            sb.append(buildHeaderManagerXml("Auth Headers", testPlan.getAuthHeaders()));
            sb.append("        <hashTree/>\n");
        }

        // Proxy settings
        if (testPlan.getProxySettings() != null && !testPlan.getProxySettings().isEmpty()) {
            sb.append("        <Arguments guiclass=\"ArgumentsPanel\" testclass=\"Arguments\" testname=\"Proxy Settings\" enabled=\"true\">\n");
            sb.append("          <collectionProp name=\"Arguments.arguments\">\n");
            for (Map.Entry<String, String> e : testPlan.getProxySettings().entrySet()) {
                sb.append("            <elementProp name=\"")
                    .append(xml(e.getKey()))
                    .append("\" elementType=\"Argument\">\n");
                sb.append("              <stringProp name=\"Argument.name\">proxy.")
                    .append(xml(e.getKey()))
                    .append("</stringProp>\n");
                sb.append("              <stringProp name=\"Argument.value\">")
                    .append(xml(e.getValue()))
                    .append("</stringProp>\n");
                sb.append("            </elementProp>\n");
            }
            sb.append("          </collectionProp>\n");
            sb.append("        </Arguments>\n");
            sb.append("        <hashTree/>\n");
        }

        // HTTP samplers y sus hashTree hijos (headers, extractores)
        for (JmeterHttpSamplerDto sampler : testPlan.getSamplers()) {
            if (sampler == null) {
                log.warn("Sampler null encontrado en convertToJmxXml, saltando");
                continue;
            }
            sb.append(buildHttpSamplerXml(sampler, testPlan.getBaseUrl()));
            sb.append("        <hashTree>\n");
            // HeaderManager por request (asegura Content-Type y Accept)
            Map<String, String> headers = new LinkedHashMap<>();
            if (sampler.getHeaders() != null) headers.putAll(sampler.getHeaders());
            // Fix: Asegura Content-Type y Accept
            if ("POST".equalsIgnoreCase(sampler.getMethod()) || "PUT".equalsIgnoreCase(sampler.getMethod())) {
                headers.putIfAbsent("Content-Type", "application/json");
            }
            headers.putIfAbsent("Accept", "application/json");
            sb.append(buildHeaderManagerXml("Headers - " + sampler.getName(), headers));
            sb.append("          <hashTree/>\n");
            // Insertar JSON Extractors declarados por el usuario sobre la respuesta de este step.
            if (sampler.getExtractors() != null) {
                for (JmeterExtractorDto extractor : sampler.getExtractors()) {
                    if (extractor == null || extractor.getRefName() == null || extractor.getRefName().isBlank()) {
                        continue;
                    }
                    sb.append(buildJsonExtractorXml(extractor));
                    sb.append("          <hashTree/>\n");
                }
            }
            sb.append("        </hashTree>\n");
        }

        // Cierre de árboles
        sb.append("      </hashTree>\n");
        sb.append("    </hashTree>\n");
        sb.append("  </hashTree>\n");
        sb.append("</jmeterTestPlan>\n");

        return sb.toString();
    }

    // Agrega un JSON Extractor (JSONPostProcessor) XML para JMeter.
    private String buildJsonExtractorXml(JmeterExtractorDto extractor) {
        String refName = safe(extractor.getRefName());
        String jsonPath = safe(extractor.getJsonPath());
        String defaultValue = (extractor.getDefaultValue() != null && !extractor.getDefaultValue().isBlank())
            ? extractor.getDefaultValue()
            : refName.toUpperCase(Locale.ROOT) + "_NOT_FOUND";

        StringBuilder sb = new StringBuilder();
        sb.append("        <JSONPostProcessor guiclass=\"JSONPostProcessorGui\" testclass=\"JSONPostProcessor\" testname=\"Extract ")
            .append(xml(refName)).append("\" enabled=\"true\">\n");
        sb.append("          <stringProp name=\"JSONPostProcessor.referenceNames\">").append(xml(refName)).append("</stringProp>\n");
        sb.append("          <stringProp name=\"JSONPostProcessor.jsonPathExprs\">").append(xml(jsonPath)).append("</stringProp>\n");
        sb.append("          <stringProp name=\"JSONPostProcessor.match_numbers\">1</stringProp>\n");
        sb.append("          <stringProp name=\"JSONPostProcessor.defaultValues\">").append(xml(defaultValue)).append("</stringProp>\n");
        sb.append("          <boolProp name=\"JSONPostProcessor.compute_concat\">false</boolProp>\n");
        sb.append("        </JSONPostProcessor>\n");
        return sb.toString();
    }

    /**
     * Genera JMX, persiste en DB y retorna metadata de export.
     */
    public JmeterExportDto exportExecutionAsJmx(String executionId, String organizationId, String currentUserId) {
        JmeterTestPlanDto plan = generateJmeterTestPlan(executionId, organizationId);
        String jmxXml = convertToJmxXml(plan);

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String filePath = "/exports/performance/exec-" + executionId + "-" + timestamp + ".jmx";

        PerformanceExecutionJmeterExport export = PerformanceExecutionJmeterExport.builder()
            .id(UUID.randomUUID().toString())
            .executionId(executionId)
            .organizationId(organizationId)
            .jmxContent(jmxXml)
            .jmxFilePath(filePath)
            .exportFormat("JMX")
            .createdBy(currentUserId)
            .exportedAt(LocalDateTime.now())
            .build();

        export = jmeterExportRepository.save(export);
        log.info("JMX export generado para execution {} en {}", executionId, filePath);

        return JmeterExportDto.builder()
            .executionId(executionId)
            .exportId(export.getId())
            .jmxFilePath(export.getJmxFilePath())
            .exportFormat(export.getExportFormat())
            .exportedAt(export.getExportedAt())
            .build();
    }

    /**
     * Retorna el contenido JMX listo para descarga.
     * Si no existe export previo, lo genera on-demand.
     */
    public byte[] downloadJmxFile(String executionId, String organizationId, String currentUserId) {
        Optional<PerformanceExecutionJmeterExport> latest = jmeterExportRepository.findLatestByExecutionId(executionId);

        PerformanceExecutionJmeterExport export = latest
            .filter(e -> organizationId.equals(e.getOrganizationId()))
            .orElseGet(() -> {
                JmeterExportDto generated = exportExecutionAsJmx(executionId, organizationId, currentUserId);
                return jmeterExportRepository.findById(generated.getExportId())
                    .orElseThrow(() -> new ExecutionNotFoundException(executionId));
            });

        return export.getJmxContent().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Exporta un script (no una ejecución) directamente a formato JMX.
     * Permite que los usuarios descarguen el .jmx para ejecutarlo en JMeter desktop.
    * Permite exportar el script en cualquier estado.
     */
    public byte[] exportScriptAsJmx(String scriptId, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!organizationId.equals(script.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(organizationId, script.getId());
        }

        PerformanceScriptAuth auth = authRepository.findByScriptId(script.getId()).orElse(null);
        PerformanceScriptProxy proxy = proxyRepository.findByScriptId(script.getId()).orElse(null);
        PerformanceScriptHttpConfig httpConfig = httpConfigRepository.findByScriptId(script.getId()).orElse(null);
        List<PerformanceScriptStep> steps = stepRepository.findEnabledStepsByScriptId(organizationId, script.getId());

        if (steps.isEmpty()) {
            throw new IllegalStateException("No hay steps para exportar a JMeter");
        }

        // Construir TestPlan sin execution (usar defaults razonables)
        List<String> warnings = new ArrayList<>();
        List<JmeterHttpSamplerDto> samplers = buildSamplers(steps, script, organizationId, httpConfig, warnings);

        if (samplers.isEmpty()) {
            throw new IllegalStateException("No hay steps exportables para JMeter (DELETE es omitido por RN-04)");
        }

        // Usar defaults: 1 VU, 1 segundo ramp-up, 60 segundos duración
        Integer users = 1;
        Integer rampUp = 1;
        Integer duration = 60;

        JmeterTestPlanDto testPlan = JmeterTestPlanDto.builder()
            .scriptId(script.getId())
            .scriptName(script.getName())
            .users(users)
            .rampUpSeconds(rampUp)
            .durationSeconds(duration)
            .baseUrl(extractBaseUrl(script.getUrl()))
            .authHeaders(resolveAuthHeaders(auth))
            .proxySettings(resolveProxySettings(proxy))
            .warnings(warnings)
            .samplers(samplers)
            .build();

        String jmxXml = convertToJmxXml(testPlan);
        log.info("JMX export generado para script {} por usuario {}", scriptId, currentUserId);
        
        return jmxXml.getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public Optional<byte[]> exportScriptVariablesAsTxt(String scriptId, String organizationId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!organizationId.equals(script.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(organizationId, script.getId());
        }

        List<PerformanceScriptVariable> variables = variableRepository
            .findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(scriptId, organizationId);

        StringBuilder sb = new StringBuilder();
        for (PerformanceScriptVariable variable : variables) {
            if (variable.getKey() == null || variable.getKey().isBlank()) {
                continue;
            }
            if (variable.getValue() == null || variable.getValue().isBlank()) {
                continue;
            }
            sb.append(variable.getKey()).append("=").append(variable.getValue()).append("\n");
        }

        if (sb.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private PerformanceExecution getExecutionOrThrow(String executionId, String organizationId) {
        PerformanceExecution execution = executionRepository.findActiveById(executionId)
            .orElseThrow(() -> new ExecutionNotFoundException(executionId));

        if (!organizationId.equals(execution.getOrganizationId())) {
            throw new UnauthorizedScriptAccessException(organizationId, executionId);
        }
        return execution;
    }

    private List<JmeterHttpSamplerDto> buildSamplers(List<PerformanceScriptStep> steps,
                                                     PerformanceScript script,
                                                     String organizationId,
                                                     PerformanceScriptHttpConfig httpConfig,
                                                     List<String> warnings) {
        List<JmeterHttpSamplerDto> samplers = new ArrayList<>();
        List<PerformanceScriptVariable> variables = variableRepository
            .findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(script.getId(), organizationId);
        Map<String, String> globalVariables = new LinkedHashMap<>();
        Map<String, Map<String, String>> variablesByStep = new HashMap<>();
        Map<String, List<JmeterExtractorDto>> extractorsByStep = new HashMap<>();
        Set<String> definedVariableKeys = new HashSet<>();

        for (PerformanceScriptVariable variable : variables) {
            if (variable.getKey() == null || variable.getKey().isBlank() || variable.getValue() == null) {
                continue;
            }
            // Variable extraida de la respuesta de un step previo -> genera un JSON Extractor,
            // NO se sustituye como literal para que JMeter resuelva ${variable} en runtime.
            if (isExtractorVariable(variable)) {
                String rawValue = variable.getValue().trim();
                String jsonPath = isJsonPath(rawValue) ? rawValue : "$." + variable.getKey();
                extractorsByStep
                    .computeIfAbsent(variable.getStepId(), ignored -> new ArrayList<>())
                    .add(JmeterExtractorDto.builder()
                        .refName(variable.getKey())
                        .jsonPath(jsonPath)
                        .defaultValue(variable.getKey().toUpperCase(Locale.ROOT) + "_NOT_FOUND")
                        .build());
                definedVariableKeys.add(variable.getKey());
                continue;
            }
            if (variable.getStepId() == null || variable.getStepId().isBlank()) {
                globalVariables.put(variable.getKey(), variable.getValue());
            } else {
                variablesByStep
                    .computeIfAbsent(variable.getStepId(), ignored -> new LinkedHashMap<>())
                    .put(variable.getKey(), variable.getValue());
            }
            definedVariableKeys.add(variable.getKey());
        }

        for (PerformanceScriptStep step : steps) {
            if (step.getMethod() == null) {
                continue;
            }

            String method = step.getMethod().trim().toUpperCase(Locale.ROOT);
            if ("DELETE".equals(method)) {
                warnings.add("RN-04: metodo DELETE omitido en step " + step.getStepOrder());
                continue;
            }

            Map<String, String> resolvedVariables = new LinkedHashMap<>(globalVariables);
            resolvedVariables.putAll(variablesByStep.getOrDefault(step.getId(), Map.of()));

            String resolvedPath = resolveTemplateText(step.getPath(), script, organizationId, resolvedVariables);
            String resolvedBody = resolveTemplateText(step.getBody(), script, organizationId, resolvedVariables);

            Map<String, String> headers = parseJsonMap(step.getHeadersJson());
            Map<String, String> query = parseJsonMap(step.getQueryParamsJson());
            headers = resolveTemplateMap(headers, script, organizationId, resolvedVariables);
            query = resolveTemplateMap(query, script, organizationId, resolvedVariables);

            samplers.add(JmeterHttpSamplerDto.builder()
                .order(step.getStepOrder())
                .name(step.getName() != null ? step.getName() : "step-" + step.getStepOrder())
                .method(method)
                .path(resolvedPath)
                .body(resolvedBody)
                .bodyType(step.getBodyType())
                .headers(headers)
                .queryParams(query)
                .timeoutMs(httpConfig != null ? httpConfig.getTimeoutMs() : null)
                .followRedirects(httpConfig != null ? httpConfig.getFollowRedirects() : Boolean.TRUE)
                .useKeepAlive(httpConfig != null ? httpConfig.getKeepAlive() : Boolean.TRUE)
                .useSslVerify(httpConfig != null ? httpConfig.getSslVerify() : Boolean.TRUE)
                .extractors(extractorsByStep.getOrDefault(step.getId(), Collections.emptyList()))
                .build());
        }

        samplers.sort((a, b) -> Integer.compare(a.getOrder(), b.getOrder()));
        collectVariableWarnings(samplers, definedVariableKeys, warnings);
        return samplers;
    }

    /**
     * Una variable se considera "extractor" cuando esta ligada a un step (de cuya respuesta
     * se extrae el valor) y o bien su scope la marca como extraida, o su valor es un JSONPath.
     */
    private boolean isExtractorVariable(PerformanceScriptVariable variable) {
        if (variable.getStepId() == null || variable.getStepId().isBlank()) {
            return false;
        }
        String scope = variable.getScope();
        if (scope != null) {
            String normalized = scope.trim().toUpperCase(Locale.ROOT);
            if (normalized.equals("EXTRACTED") || normalized.equals("EXTRACTOR")
                || normalized.equals("EXTRACT") || normalized.equals("RESPONSE")) {
                return true;
            }
        }
        String value = variable.getValue();
        return value != null && isJsonPath(value.trim());
    }

    private boolean isJsonPath(String value) {
        return value != null && (value.startsWith("$.") || value.startsWith("$["));
    }

    /**
     * Detecta referencias ${variable} en los samplers que no corresponden a ninguna variable
     * definida ni extractor declarado, y agrega un warning. Cubre inconsistencias de nombres
     * (p. ej. usar ${authToken} cuando el extractor se llama ${token}).
     */
    private void collectVariableWarnings(List<JmeterHttpSamplerDto> samplers,
                                         Set<String> definedVariableKeys,
                                         List<String> warnings) {
        Pattern reference = Pattern.compile("\\$\\{([A-Za-z0-9_]+)}");
        Set<String> reported = new HashSet<>();
        for (JmeterHttpSamplerDto sampler : samplers) {
            List<String> texts = new ArrayList<>();
            texts.add(sampler.getPath());
            texts.add(sampler.getBody());
            if (sampler.getHeaders() != null) {
                texts.addAll(sampler.getHeaders().keySet());
                texts.addAll(sampler.getHeaders().values());
            }
            if (sampler.getQueryParams() != null) {
                texts.addAll(sampler.getQueryParams().keySet());
                texts.addAll(sampler.getQueryParams().values());
            }
            for (String text : texts) {
                if (text == null) {
                    continue;
                }
                Matcher matcher = reference.matcher(text);
                while (matcher.find()) {
                    String var = matcher.group(1);
                    // Variables de sistema resueltas aparte (auth/secretos) no se validan aqui.
                    if (var.startsWith("AUTH_") || var.startsWith("SECRET_")) {
                        continue;
                    }
                    if (definedVariableKeys.contains(var)) {
                        continue;
                    }
                    if (reported.add(sampler.getName() + "::" + var)) {
                        warnings.add("La variable ${" + var + "} se usa en el step '" + sampler.getName()
                            + "' pero no esta definida como variable ni como extractor. Verifique el nombre (posible inconsistencia).");
                    }
                }
            }
        }
    }

    private String resolveTemplateText(String text, PerformanceScript script, String organizationId) {
        return resolveTemplateText(text, script, organizationId, Collections.emptyMap());
    }

    private String resolveTemplateText(String text,
                                       PerformanceScript script,
                                       String organizationId,
                                       Map<String, String> variableValues) {
        if (text == null || text.isBlank()) {
            return text;
        }

        String resolved = resolveScriptVariables(text, variableValues);

        // Resuelve variables de ambiente ${var}
        if (script.getEnvironmentId() != null && !script.getEnvironmentId().isBlank()) {
            resolved = environmentService.resolveEnvironmentVariables(script.getEnvironmentId(), resolved, organizationId);
        }

        // Valida secretos referenciados ${secret:alias} y reemplaza por variable segura de JMeter
        Matcher matcher = SECRET_PATTERN.matcher(resolved);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String alias = matcher.group(1);
            // valida existencia / vigencia, sin exponer plaintext
            secretService.resolveSecretValue(alias, organizationId);
            String replacement = "${SECRET_" + alias.toUpperCase(Locale.ROOT).replace('-', '_') + "}";
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(buffer);

        return buffer.toString();
    }

    private String resolveScriptVariables(String text, Map<String, String> variableValues) {
        if (text == null || text.isBlank() || variableValues == null || variableValues.isEmpty()) {
            return text;
        }

        String resolved = text;
        for (Map.Entry<String, String> entry : variableValues.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (key == null || key.isBlank() || value == null) {
                continue;
            }
            resolved = resolved.replace("${" + key + "}", value);
            resolved = resolved.replace("{{" + key + "}}", value);
        }
        return resolved;
    }

    private Map<String, String> resolveTemplateMap(Map<String, String> values,
                                                   PerformanceScript script,
                                                   String organizationId,
                                                   Map<String, String> variableValues) {
        if (values == null || values.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<String, String> resolved = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String key = resolveTemplateText(entry.getKey(), script, organizationId, variableValues);
            String value = resolveTemplateText(entry.getValue(), script, organizationId, variableValues);
            resolved.put(key, value);
        }
        return resolved;
    }

    private Map<String, String> parseJsonMap(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return Collections.emptyMap();
        }

        try {
            return objectMapper.readValue(rawJson, new TypeReference<Map<String, String>>() {});
        } catch (Exception ignored) {
            return Collections.emptyMap();
        }
    }

    private Map<String, String> resolveAuthHeaders(PerformanceScriptAuth auth) {
        if (auth == null || auth.getAuthType() == null) {
            return Collections.emptyMap();
        }

        Map<String, String> headers = new LinkedHashMap<>();
        AuthType type = auth.getAuthType();

        switch (type) {
            case BEARER -> headers.put("Authorization", "Bearer ${AUTH_BEARER_TOKEN}");
            case JWT -> {
                String headerName = auth.getHeaderName() != null && !auth.getHeaderName().isBlank()
                    ? auth.getHeaderName()
                    : "Authorization";
                String prefix = auth.getPrefix() != null ? auth.getPrefix() : "Bearer";
                headers.put(headerName, prefix + " ${AUTH_JWT_TOKEN}");
            }
            case BASIC -> headers.put("Authorization", "Basic ${AUTH_BASIC_BASE64}");
            case APIKEY -> {
                String headerName = auth.getHeaderName() != null && !auth.getHeaderName().isBlank()
                    ? auth.getHeaderName()
                    : "X-API-Key";
                headers.put(headerName, "${AUTH_API_KEY}");
            }
            default -> {
                // no-op
            }
        }

        return headers;
    }

    private Map<String, String> resolveProxySettings(PerformanceScriptProxy proxy) {
        if (proxy == null) {
            return Collections.emptyMap();
        }

        Map<String, String> proxySettings = new LinkedHashMap<>();
        proxySettings.put("host", safe(proxy.getProxyHost()));
        proxySettings.put("port", proxy.getProxyPort() != null ? String.valueOf(proxy.getProxyPort()) : "");
        proxySettings.put("protocol", proxy.getProtocol() != null ? proxy.getProtocol().name() : "");
        if (proxy.getUsername() != null && !proxy.getUsername().isBlank()) {
            proxySettings.put("username", proxy.getUsername());
            proxySettings.put("password", "${PROXY_PASSWORD}");
        }
        return proxySettings;
    }

    private Integer resolveUsers(String executionMode) {
        if (executionMode == null) {
            return 10;
        }
        return switch (executionMode.toUpperCase(Locale.ROOT)) {
            case "SMOKE" -> 1;
            case "LOAD" -> 20;
            case "STRESS" -> 50;
            default -> 10;
        };
    }

    private Integer resolveRampUp(String executionMode) {
        if (executionMode == null) {
            return 30;
        }
        return switch (executionMode.toUpperCase(Locale.ROOT)) {
            case "SMOKE" -> 1;
            case "LOAD" -> 120;
            case "STRESS" -> 180;
            default -> 30;
        };
    }

    private Integer resolveDuration(String executionMode) {
        if (executionMode == null) {
            return 300;
        }
        return switch (executionMode.toUpperCase(Locale.ROOT)) {
            case "SMOKE" -> 60;
            case "LOAD" -> 600;
            case "STRESS" -> 1200;
            default -> 300;
        };
    }

    private String extractBaseUrl(String scriptUrl) {
        if (scriptUrl == null || scriptUrl.isBlank()) {
            return "";
        }

        String u = scriptUrl.trim();
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            return "";
        }

        try {
            java.net.URI uri = java.net.URI.create(u);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            int port = uri.getPort();
            if (host == null) {
                return "";
            }
            return scheme + "://" + host + (port > 0 ? ":" + port : "");
        } catch (Exception e) {
            return "";
        }
    }

    private String buildHttpSamplerXml(JmeterHttpSamplerDto sampler, String baseUrl) {
        String domain = "";
        String protocol = "";
        int port = 0;

        if (baseUrl != null && !baseUrl.isBlank()) {
            try {
                java.net.URI uri = java.net.URI.create(baseUrl);
                domain = safe(uri.getHost());
                protocol = safe(uri.getScheme());
                port = uri.getPort();
            } catch (Exception ignored) {
                // defaults
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("        <HTTPSamplerProxy guiclass=\"HttpTestSampleGui\" testclass=\"HTTPSamplerProxy\" testname=\"")
            .append(xml(sampler.getName()))
            .append("\" enabled=\"true\">\n");
        sb.append("          <stringProp name=\"HTTPSampler.domain\">")
            .append(xml(domain))
            .append("</stringProp>\n");
        sb.append("          <stringProp name=\"HTTPSampler.protocol\">")
            .append(xml(protocol))
            .append("</stringProp>\n");
        sb.append("          <stringProp name=\"HTTPSampler.port\">")
            .append(port > 0 ? port : "")
            .append("</stringProp>\n");
        sb.append("          <stringProp name=\"HTTPSampler.path\">")
            .append(xml(safe(sampler.getPath())))
            .append("</stringProp>\n");
        sb.append("          <stringProp name=\"HTTPSampler.method\">")
            .append(xml(safe(sampler.getMethod())))
            .append("</stringProp>\n");
        sb.append("          <boolProp name=\"HTTPSampler.follow_redirects\">")
            .append(Boolean.TRUE.equals(sampler.getFollowRedirects()))
            .append("</boolProp>\n");
        sb.append("          <boolProp name=\"HTTPSampler.use_keepalive\">")
            .append(Boolean.TRUE.equals(sampler.getUseKeepAlive()))
            .append("</boolProp>\n");

        if (sampler.getTimeoutMs() != null) {
            sb.append("          <stringProp name=\"HTTPSampler.connect_timeout\">")
                .append(sampler.getTimeoutMs())
                .append("</stringProp>\n");
            sb.append("          <stringProp name=\"HTTPSampler.response_timeout\">")
                .append(sampler.getTimeoutMs())
                .append("</stringProp>\n");
        }

        // Query params - siempre incluir el elementProp aunque esté vacío (requerido por JMeter)
        boolean hasBody = sampler.getBody() != null && !sampler.getBody().isBlank();
        boolean hasQueryParams = sampler.getQueryParams() != null && !sampler.getQueryParams().isEmpty();

        if (hasBody) {
            // POST/PUT/PATCH con body raw
            sb.append("          <boolProp name=\"HTTPSampler.postBodyRaw\">true</boolProp>\n");
            sb.append("          <elementProp name=\"HTTPsampler.Arguments\" elementType=\"Arguments\" guiclass=\"HTTPArgumentsPanel\" testclass=\"Arguments\" testname=\"User Defined Variables\" enabled=\"true\">\n");
            sb.append("            <collectionProp name=\"Arguments.arguments\">\n");
            sb.append("              <elementProp name=\"\" elementType=\"HTTPArgument\">\n");
            sb.append("                <boolProp name=\"HTTPArgument.always_encode\">false</boolProp>\n");
            sb.append("                <stringProp name=\"Argument.value\">")
                .append(xml(sampler.getBody()))
                .append("</stringProp>\n");
            sb.append("                <stringProp name=\"Argument.metadata\">=</stringProp>\n");
            sb.append("              </elementProp>\n");
            sb.append("            </collectionProp>\n");
            sb.append("          </elementProp>\n");
        } else if (hasQueryParams) {
            sb.append("          <elementProp name=\"HTTPsampler.Arguments\" elementType=\"Arguments\" guiclass=\"HTTPArgumentsPanel\" testclass=\"Arguments\" testname=\"User Defined Variables\" enabled=\"true\">\n");
            sb.append("            <collectionProp name=\"Arguments.arguments\">\n");
            for (Map.Entry<String, String> e : sampler.getQueryParams().entrySet()) {
                sb.append("              <elementProp name=\"")
                    .append(xml(e.getKey()))
                    .append("\" elementType=\"HTTPArgument\">\n");
                sb.append("                <boolProp name=\"HTTPArgument.always_encode\">true</boolProp>\n");
                sb.append("                <stringProp name=\"Argument.name\">")
                    .append(xml(e.getKey()))
                    .append("</stringProp>\n");
                sb.append("                <stringProp name=\"Argument.value\">")
                    .append(xml(e.getValue()))
                    .append("</stringProp>\n");
                sb.append("                <boolProp name=\"HTTPArgument.use_equals\">true</boolProp>\n");
                sb.append("              </elementProp>\n");
            }
            sb.append("            </collectionProp>\n");
            sb.append("          </elementProp>\n");
        } else {
            // Sin body ni query params: incluir elementProp vacío (requerido por JMeter para evitar NullPointerException)
            sb.append("          <elementProp name=\"HTTPsampler.Arguments\" elementType=\"Arguments\" guiclass=\"HTTPArgumentsPanel\" testclass=\"Arguments\" testname=\"User Defined Variables\" enabled=\"true\">\n");
            sb.append("            <collectionProp name=\"Arguments.arguments\"/>\n");
            sb.append("          </elementProp>\n");
        }

        sb.append("        </HTTPSamplerProxy>\n");
        return sb.toString();
    }

    private String buildHeaderManagerXml(String testName, Map<String, String> headers) {
        StringBuilder sb = new StringBuilder();
        sb.append("        <HeaderManager guiclass=\"HeaderPanel\" testclass=\"HeaderManager\" testname=\"")
            .append(xml(testName))
            .append("\" enabled=\"true\">\n");
        sb.append("          <collectionProp name=\"HeaderManager.headers\">\n");
        for (Map.Entry<String, String> header : headers.entrySet()) {
            sb.append("            <elementProp name=\"")
                .append(xml(header.getKey()))
                .append("\" elementType=\"Header\">\n");
            sb.append("              <stringProp name=\"Header.name\">")
                .append(xml(header.getKey()))
                .append("</stringProp>\n");
            sb.append("              <stringProp name=\"Header.value\">")
                .append(xml(header.getValue()))
                .append("</stringProp>\n");
            sb.append("            </elementProp>\n");
        }
        sb.append("          </collectionProp>\n");
        sb.append("        </HeaderManager>\n");
        return sb.toString();
    }

    private String xml(String value) {
        if (value == null) {
            return "";
        }
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;");
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
