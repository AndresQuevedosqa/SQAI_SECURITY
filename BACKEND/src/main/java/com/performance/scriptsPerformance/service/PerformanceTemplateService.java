package com.performance.scriptsPerformance.service;

import com.performance.scriptsPerformance.dto.CreateScriptDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptDto;
import com.performance.scriptsPerformance.dto.PerformanceTemplateDto;
import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import com.performance.scriptsPerformance.exception.TemplateNotFoundException;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Servicio que administra plantillas predefinidas de scripts de performance.
 * Plantillas disponibles:
 * - smoke-rapido
 * - carga-estandar
 * - stress-escalonado
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceTemplateService {

    public static final String TEMPLATE_SMOKE = "smoke-rapido";
    public static final String TEMPLATE_CARGA = "carga-estandar";
    public static final String TEMPLATE_STRESS = "stress-escalonado";

    private final PerformanceScriptService scriptService;
    private final PerformanceScriptStepRepository stepRepository;

    /**
     * Retorna la lista de plantillas disponibles.
     */
    @Transactional(readOnly = true)
    public List<PerformanceTemplateDto> getTemplatesList() {
        return List.of(
            buildSmokeTemplate(),
            buildLoadTemplate(),
            buildStressTemplate()
        );
    }

    /**
     * Retorna el detalle de una plantilla específica.
     */
    @Transactional(readOnly = true)
    public PerformanceTemplateDto getTemplateDetail(String templateId) {
        return switch (normalizeTemplateId(templateId)) {
            case TEMPLATE_SMOKE -> buildSmokeTemplate();
            case TEMPLATE_CARGA -> buildLoadTemplate();
            case TEMPLATE_STRESS -> buildStressTemplate();
            default -> throw new TemplateNotFoundException(templateId);
        };
    }

    /**
     * Crea un script nuevo a partir de una plantilla.
     * Los campos name, urlBase y environment se parametrizan; el resto se preconfigura.
     */
    public PerformanceScriptDto createScriptFromTemplate(
            String templateId,
            String scriptName,
            String urlBase,
            String environmentId,
            String collectionId,
            String organizationId,
            String currentUserId) {

        PerformanceTemplateDto template = getTemplateDetail(templateId);

        String normalizedBaseUrl = normalizeBaseUrl(urlBase);
        String defaultUrl = normalizedBaseUrl + template.getDefaultPath();

        CreateScriptDto createScriptDto = CreateScriptDto.builder()
            .name(scriptName)
            .description(buildTemplateDescription(template))
            .method(template.getDefaultMethod())
            .url(defaultUrl)
            .scriptType(template.getProfile())
            .testMode(Boolean.TRUE)
            .environmentId(environmentId)
            .collectionId(collectionId)
            .build();

        PerformanceScriptDto createdScript = scriptService.createScript(createScriptDto, organizationId, currentUserId);

        createTemplateDefaultSteps(template, createdScript.getId(), organizationId, currentUserId);

        return scriptService.getScriptDetail(createdScript.getId(), organizationId);
    }

    private void createTemplateDefaultSteps(
            PerformanceTemplateDto template,
            String scriptId,
            String organizationId,
            String currentUserId) {

        switch (template.getId()) {
            case TEMPLATE_SMOKE -> createSmokeSteps(scriptId, organizationId, currentUserId);
            case TEMPLATE_CARGA -> createLoadSteps(scriptId, organizationId, currentUserId);
            case TEMPLATE_STRESS -> createStressSteps(scriptId, organizationId, currentUserId);
            default -> throw new TemplateNotFoundException(template.getId());
        }
    }

    private void createSmokeSteps(String scriptId, String organizationId, String currentUserId) {
        stepRepository.save(buildStep(scriptId, organizationId, currentUserId, 1,
            "Healthcheck", "GET", "/health", "{}", "{}", null, null));
    }

    private void createLoadSteps(String scriptId, String organizationId, String currentUserId) {
        stepRepository.save(buildStep(scriptId, organizationId, currentUserId, 1,
            "Healthcheck", "GET", "/health", "{}", "{}", null, null));

        stepRepository.save(buildStep(scriptId, organizationId, currentUserId, 2,
            "Status API", "GET", "/api/status", "{}", "{}", null, null));

        stepRepository.save(buildStep(scriptId, organizationId, currentUserId, 3,
            "Search API", "POST", "/api/search", "{\"Content-Type\":\"application/json\"}", "{}",
            "json", "{\"query\":\"sample\",\"limit\":25}"));
    }

    private void createStressSteps(String scriptId, String organizationId, String currentUserId) {
        stepRepository.save(buildStep(scriptId, organizationId, currentUserId, 1,
            "Auth", "POST", "/api/auth/login", "{\"Content-Type\":\"application/json\"}", "{}",
            "json", "{\"username\":\"${user}\",\"password\":\"${secret:password}\"}"));

        stepRepository.save(buildStep(scriptId, organizationId, currentUserId, 2,
            "Dashboard", "GET", "/api/dashboard", "{}", "{}", null, null));

        stepRepository.save(buildStep(scriptId, organizationId, currentUserId, 3,
            "Search Heavy", "POST", "/api/search/advanced", "{\"Content-Type\":\"application/json\"}", "{}",
            "json", "{\"query\":\"stress-test\",\"facets\":[\"a\",\"b\",\"c\"],\"pageSize\":100}"));

        stepRepository.save(buildStep(scriptId, organizationId, currentUserId, 4,
            "Metrics", "GET", "/api/metrics", "{}", "{}", null, null));
    }

    private PerformanceScriptStep buildStep(
            String scriptId,
            String organizationId,
            String currentUserId,
            int order,
            String name,
            String method,
            String path,
            String headersJson,
            String queryParamsJson,
            String bodyType,
            String body) {

        return PerformanceScriptStep.builder()
            .id(UUID.randomUUID().toString())
            .scriptId(scriptId)
            .organizationId(organizationId)
            .stepOrder(order)
            .name(name)
            .method(method)
            .path(path)
            .headersJson(headersJson)
            .queryParamsJson(queryParamsJson)
            .bodyType(bodyType)
            .body(body)
            .enabled(Boolean.TRUE)
            .createdBy(currentUserId)
            .updatedBy(currentUserId)
            .build();
    }

    private PerformanceTemplateDto buildSmokeTemplate() {
        return PerformanceTemplateDto.builder()
            .id(TEMPLATE_SMOKE)
            .name("Smoke rapido")
            .description("Valida disponibilidad basica con 1 usuario virtual por 1 minuto")
            .profile("SMOKE")
            .virtualUsers(1)
            .durationMinutes(1)
            .rampUpSeconds(5)
            .maxVirtualUsers(1)
            .stagesDescription("Single stage: 1 VU durante 1 minuto")
            .defaultMethod("GET")
            .defaultPath("/health")
            .build();
    }

    private PerformanceTemplateDto buildLoadTemplate() {
        return PerformanceTemplateDto.builder()
            .id(TEMPLATE_CARGA)
            .name("Carga estandar")
            .description("Carga sostenida de 20 VUs durante 10 minutos con ramp-up de 2 minutos")
            .profile("LOAD")
            .virtualUsers(20)
            .durationMinutes(10)
            .rampUpSeconds(120)
            .maxVirtualUsers(20)
            .stagesDescription("Ramp-up 2 min hasta 20 VUs, hold 8 min")
            .defaultMethod("GET")
            .defaultPath("/api/status")
            .build();
    }

    private PerformanceTemplateDto buildStressTemplate() {
        return PerformanceTemplateDto.builder()
            .id(TEMPLATE_STRESS)
            .name("Stress escalonado")
            .description("Escala progresivamente hasta 50 VUs en 20 minutos")
            .profile("STRESS")
            .virtualUsers(10)
            .durationMinutes(20)
            .rampUpSeconds(180)
            .maxVirtualUsers(50)
            .stagesDescription("10->25->50 VUs en etapas de 6/7/7 minutos")
            .defaultMethod("POST")
            .defaultPath("/api/auth/login")
            .build();
    }

    private String normalizeTemplateId(String templateId) {
        if (templateId == null) {
            return "";
        }
        return templateId.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeBaseUrl(String urlBase) {
        if (urlBase == null || urlBase.isBlank()) {
            return "";
        }
        String normalized = urlBase.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private String buildTemplateDescription(PerformanceTemplateDto template) {
        return "Creado desde plantilla '" + template.getName() + "'. " +
            "Config sugerida: " + template.getVirtualUsers() + " VUs, " +
            template.getDurationMinutes() + " min, ramp-up " + template.getRampUpSeconds() + "s.";
    }
}
