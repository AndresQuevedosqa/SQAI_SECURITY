package com.performance.scriptsPerformance.service;

import com.performance.scriptsPerformance.dto.CreateScriptDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptAssertionDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptSummaryDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptAuthDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptExtractorDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptHttpConfigDto;
import com.performance.scriptsPerformance.dto.PerformanceParentScriptModelDto;
import com.performance.scriptsPerformance.dto.PerformanceParentScriptViewDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptProxyDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptStepDto;
import com.performance.scriptsPerformance.dto.ScriptVariableDto;
import com.performance.scriptsPerformance.dto.UpdateScriptDto;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.entity.PerformanceScriptAuth;
import com.performance.scriptsPerformance.entity.PerformanceScriptHttpConfig;
import com.performance.scriptsPerformance.entity.PerformanceScriptProxy;
import com.performance.scriptsPerformance.enums.ScriptStatus;
import com.performance.scriptsPerformance.exception.InvalidScriptStateException;
import com.performance.scriptsPerformance.exception.ScriptNotFoundException;
import com.performance.scriptsPerformance.exception.ScriptValidationException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceExecutionRepository;
import com.performance.scriptsPerformance.repository.PerformanceExecutionResultRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptAssertionRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptAuthRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptExtractorRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptHttpConfigRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptProxyRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptVariableRepository;
import com.performance.scriptsPerformance.validator.PerformanceScriptValidator;
import com.performance.scriptsPerformance.validator.ValidationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * Servicio que encapsula la lógica de ciclo de vida del script de performance.
 * Implementa validación, autorización y transiciones de estado.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceScriptService {

    private static final String DUPLICATE_NAME_MESSAGE = "No deben haber dos scripts con el mismo nombre dentro de la organización";

    private final PerformanceScriptRepository scriptRepository;
    private final PerformanceScriptStepRepository stepRepository;
    private final PerformanceScriptAuthRepository authRepository;
    private final PerformanceScriptAssertionRepository assertionRepository;
    private final PerformanceScriptExtractorRepository extractorRepository;
    private final PerformanceScriptVariableRepository variableRepository;
    private final PerformanceScriptProxyRepository proxyRepository;
    private final PerformanceScriptHttpConfigRepository httpConfigRepository;
    private final PerformanceExecutionRepository executionRepository;
    private final PerformanceExecutionResultRepository executionResultRepository;
    private final PerformanceScriptValidator validator;
    private final SecretService secretService;

    /**
     * Crea un nuevo script de performance.
     * Valida campos y persiste si es válido.
     */
    public PerformanceScriptDto createScript(CreateScriptDto dto, String organizationId, String currentUserId) {
        if (dto == null) {
            throw new ScriptValidationException("DTO de creación no puede ser nulo");
        }

        if (dto.getName() != null && !dto.getName().isBlank()) {
            validateUniqueNameForCreate(organizationId, dto.getName());
        }

        // Crear entidad
        PerformanceScript script = PerformanceScript.builder()
            .id(UUID.randomUUID().toString())
            .name(dto.getName())
            .description(dto.getDescription())
            .method(dto.getMethod())
            .url(dto.getUrl())
            .scriptType(dto.getScriptType())
            .testMode(dto.getTestMode() != null ? dto.getTestMode() : false)
            // El script se crea como entidad padre; environment/collection se asocian en pasos posteriores.
            .environmentId(null)
            .collectionId(null)
            .organizationId(organizationId)
            .status(ScriptStatus.DRAFT)
            .version(1)
            .createdBy(currentUserId)
            .updatedBy(currentUserId)
            .build();

        // Validar
        ValidationResult result = validator.validateScriptCreation(script);
        if (!result.isValid()) {
            throw new ScriptValidationException(String.join(", ", result.getErrors()));
        }

        // Persistir
        script = scriptRepository.save(script);

        return toDto(script);
    }

    /**
     * Edita un script existente.
     * Valida transición de estado y autorización.
     */
    public PerformanceScriptDto editScript(String scriptId, UpdateScriptDto dto, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        // RN-05: Script archivado no puede editarse
        if (script.getStatus() == ScriptStatus.ARCHIVADO) {
            throw new InvalidScriptStateException(ScriptStatus.ARCHIVADO.toString(), "editar");
        }

        // Actualizar campos
        if (dto.getName() != null) {
            validateUniqueNameForEdit(organizationId, scriptId, dto.getName());
            script.setName(dto.getName());
        }
        if (dto.getDescription() != null) {
            script.setDescription(dto.getDescription());
        }
        if (dto.getMethod() != null) {
            script.setMethod(dto.getMethod());
        }
        if (dto.getUrl() != null) {
            script.setUrl(dto.getUrl());
        }
        if (dto.getScriptType() != null) {
            script.setScriptType(dto.getScriptType());
        }
        if (dto.getTestMode() != null) {
            script.setTestMode(dto.getTestMode());
        }
        if (dto.getEnvironmentId() != null) {
            script.setEnvironmentId(dto.getEnvironmentId());
        }
        if (dto.getCollectionId() != null) {
            script.setCollectionId(dto.getCollectionId());
        }

        script.setUpdatedBy(currentUserId);
        script.setUpdatedAt(LocalDateTime.now());

        // Validar antes de persistir
        ValidationResult result = validator.validateScriptCreation(script);
        if (!result.isValid()) {
            throw new ScriptValidationException(String.join(", ", result.getErrors()));
        }

        script = scriptRepository.save(script);
        return toDto(script);
    }

    /**
     * Marca un script como Listo (LISTO).
     * Realiza validaciones exhaustivas antes de la transición de estado.
     */
    public PerformanceScriptDto markScriptAsReady(String scriptId, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        // Solo DRAFT puede pasar a LISTO
        if (script.getStatus() != ScriptStatus.DRAFT) {
            throw new InvalidScriptStateException(script.getStatus().toString(), "marcar como listo");
        }

        // Validar completamente el script
        ValidationResult result = validator.validateScriptCreation(script);
        if (!result.isValid()) {
            throw new ScriptValidationException("Script no válido: " + String.join(", ", result.getErrors()));
        }

        // Transición de estado
        script.setStatus(ScriptStatus.LISTO);
        script.setUpdatedBy(currentUserId);
        script.setUpdatedAt(LocalDateTime.now());
        script.setVersion(script.getVersion() + 1);

        script = scriptRepository.save(script);
        return toDto(script);
    }

    /**
     * Archiva un script.
     * RN-09: Solo Líder puede archivar.
     */
    public PerformanceScriptDto archiveScript(String scriptId, String organizationId, String currentUserId, boolean isLeader) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        // RN-09: Solo Líder puede archivar
        if (!isLeader) {
            throw new UnauthorizedScriptAccessException("Solo Líder puede archivar scripts", null);
        }

        // Solo LISTO o DRAFT pueden pasar a ARCHIVADO
        if (script.getStatus() != ScriptStatus.LISTO && script.getStatus() != ScriptStatus.DRAFT) {
            throw new InvalidScriptStateException(script.getStatus().toString(), "archivar");
        }

        // Transición de estado
        script.setStatus(ScriptStatus.ARCHIVADO);
        script.setUpdatedBy(currentUserId);
        script.setUpdatedAt(LocalDateTime.now());

        script = scriptRepository.save(script);
        return toDto(script);
    }

    /**
     * Obtiene el detalle completo de un script con todas sus relaciones.
     */
    @Transactional(readOnly = true)
    public PerformanceScriptDto getScriptDetail(String scriptId, String organizationId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException("Usuario", scriptId);
        }

        // Cargar relaciones sin mutar la entidad gestionada por Hibernate.
        PerformanceScript hydrated = PerformanceScript.builder()
            .id(script.getId())
            .collectionId(script.getCollectionId())
            .organizationId(script.getOrganizationId())
            .name(script.getName())
            .description(script.getDescription())
            .method(script.getMethod())
            .url(script.getUrl())
            .scriptType(script.getScriptType())
            .testMode(script.getTestMode())
            .environmentId(script.getEnvironmentId())
            .status(script.getStatus())
            .version(script.getVersion())
            .createdAt(script.getCreatedAt())
            .updatedAt(script.getUpdatedAt())
            .createdBy(script.getCreatedBy())
            .updatedBy(script.getUpdatedBy())
            .deletedAt(script.getDeletedAt())
            .build();

        hydrated.setSteps(stepRepository.findByScriptIdOrderByStepOrder(scriptId));
        hydrated.setExtractors(extractorRepository.findByScriptId(scriptId));
        hydrated.setAssertions(assertionRepository.findByScriptId(scriptId));
        hydrated.setAuth(authRepository.findByScriptId(scriptId).orElse(null));
        hydrated.setProxy(proxyRepository.findByScriptId(scriptId).orElse(null));
        hydrated.setHttpConfig(httpConfigRepository.findByScriptId(scriptId).orElse(null));

        return toDto(hydrated);
    }

    /**
     * Lista scripts de una organización con filtros y paginación.
     */
    @Transactional(readOnly = true)
    public Page<PerformanceScriptDto> listScriptsByOrganization(String organizationId, ScriptStatus status, Pageable pageable) {
        Page<PerformanceScript> scripts;

        if (status != null) {
            scripts = scriptRepository.findByOrganizationIdAndStatus(organizationId, status, pageable);
        } else {
            scripts = scriptRepository.findActiveScriptsByOrganizationId(organizationId, pageable);
        }

        return scripts.map(this::toDto);
    }

    @Transactional(readOnly = true)
    public java.util.List<PerformanceScriptDto> listAllScriptsByOrganization(String organizationId) {
        return scriptRepository.findActiveScriptsByOrganizationId(organizationId, Pageable.unpaged())
            .getContent()
            .stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public PerformanceScriptStepDto getScriptStepDetail(String scriptId,
                                                        String stepId,
                                                        String organizationId,
                                                        String currentUserId) {
        PerformanceScriptDto detail = getScriptDetail(scriptId, organizationId);

        if (detail.getSteps() == null || detail.getSteps().isEmpty()) {
            throw new ScriptValidationException("El script no tiene requests configurados");
        }

        return detail.getSteps().stream()
            .filter(step -> stepId.equals(step.getId()))
            .findFirst()
            .orElseThrow(() -> new UnauthorizedScriptAccessException(currentUserId, stepId));
    }

        @Transactional(readOnly = true)
        public PerformanceParentScriptViewDto getParentScriptView(String scriptId, String organizationId) {
        PerformanceScriptDto detail = getScriptDetail(scriptId, organizationId);

        List<PerformanceScriptStepDto> requests = detail.getSteps() != null ? detail.getSteps() : Collections.emptyList();
        List<ScriptVariableDto> variables = detail.getVariables() != null ? detail.getVariables() : Collections.emptyList();

        boolean hasImportedSignals = variables.stream()
            .anyMatch(v -> v.getScope() != null && "imported".equalsIgnoreCase(v.getScope()));

        return PerformanceParentScriptViewDto.builder()
            .id(detail.getId())
            .name(detail.getName())
            .description(detail.getDescription())
            .clientId(null)
            .clientName(null)
            .userId(detail.getCreatedBy())
            .scriptModel(PerformanceParentScriptModelDto.builder()
                .requests(requests)
                .variables(variables)
                .dataFiles(Collections.emptyList())
                .protocol("http")
                .build())
            .scriptType(detail.getScriptType())
            .origin(hasImportedSignals ? "imported" : "manual")
            .createdAt(detail.getCreatedAt())
            .updatedAt(detail.getUpdatedAt())
            .build();
        }

    @Transactional(readOnly = true)
    public PerformanceScriptSummaryDto getScriptSummary(String scriptId,
                                                        String organizationId,
                                                        String userId,
                                                        String username,
                                                        String organizationName) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(userId, scriptId);
        }

        int totalSteps = stepRepository.findByScriptIdOrderByStepOrder(scriptId).size();

        return PerformanceScriptSummaryDto.builder()
            .scriptId(script.getId())
            .name(script.getName())
            .description(script.getDescription())
            .organizationName(organizationName)
            .userId(userId)
            .username(username)
            .scriptType(script.getScriptType())
            .totalSteps(totalSteps)
            .build();
    }

    @Transactional(readOnly = true)
    public Page<PerformanceScriptSummaryDto> listScriptSummaries(String organizationId,
                                                                  String userId,
                                                                  String username,
                                                                  String organizationName,
                                                                  String name,
                                                                  String scriptType,
                                                                  Pageable pageable) {
        String normalizedName = normalizeFilter(name);
        String normalizedScriptType = normalizeFilter(scriptType);

        return scriptRepository.findActiveScriptsByOrganizationIdWithFilters(organizationId, normalizedName, normalizedScriptType, pageable)
            .map(script -> PerformanceScriptSummaryDto.builder()
                .scriptId(script.getId())
                .name(script.getName())
                .description(script.getDescription())
                .organizationName(organizationName)
                .userId(userId)
                .username(username)
                .scriptType(script.getScriptType())
                .totalSteps((int) stepRepository.countByScriptId(script.getId()))
                .build());
    }

    private String normalizeFilter(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    /**
     * Soft delete de un script.
     * Valida que no tenga ejecuciones guardadas.
     */
    public void deleteScript(String scriptId, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        // Validar que no tiene ejecuciones guardadas
        long savedExecutions = executionRepository.findByScriptIdAndIsSaved(scriptId, Pageable.unpaged()).getTotalElements();
        if (savedExecutions > 0) {
            throw new InvalidScriptStateException("Script", "eliminar porque tiene ejecuciones guardadas");
        }

        // Soft delete
        script.setDeletedAt(LocalDateTime.now());
        scriptRepository.save(script);
    }

    /**
     * Establece la autenticación default para un script.
     * Encripta valores sensibles (encryption-first).
     */
    public PerformanceScriptAuthDto setScriptAuth(String scriptId, PerformanceScriptAuthDto authDto, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        if (authDto == null) {
            throw new ScriptValidationException("DTO de autenticación no puede ser nulo");
        }

        // Obtener o crear
        PerformanceScriptAuth auth = authRepository.findByScriptId(scriptId)
            .orElse(PerformanceScriptAuth.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(scriptId)
                .organizationId(organizationId)
                .build());

        auth.setAuthType(authDto.getAuthType());
        // En producción, aquí iría la encriptación real
        // Por ahora marcamos que debe estar encriptado
        auth.setHeaderName(authDto.getHeaderName());
        auth.setPrefix(authDto.getPrefix());
        auth.setUpdatedBy(currentUserId);
        auth.setUpdatedAt(LocalDateTime.now());

        auth = authRepository.save(auth);

        // Validar
        ValidationResult result = validator.validateAuth(auth);
        if (!result.isValid()) {
            throw new ScriptValidationException(String.join(", ", result.getErrors()));
        }

        return PerformanceScriptAuthDto.fromEntity(auth);
    }

    /**
     * Establece la configuración de proxy para un script.
     * Encripta credenciales.
     */
    public PerformanceScriptProxyDto setScriptProxy(String scriptId, PerformanceScriptProxyDto proxyDto, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        if (proxyDto == null) {
            throw new ScriptValidationException("DTO de proxy no puede ser nulo");
        }

        // Obtener o crear
        PerformanceScriptProxy proxy = proxyRepository.findByScriptId(scriptId)
            .orElse(PerformanceScriptProxy.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(scriptId)
                .organizationId(organizationId)
                .build());

        proxy.setProxyHost(proxyDto.getProxyHost());
        proxy.setProxyPort(proxyDto.getProxyPort());
        proxy.setProtocol(proxyDto.getProtocol());
        proxy.setUsername(proxyDto.getUsername());
        // En producción, aquí iría la encriptación real
        proxy.setUpdatedBy(currentUserId);
        proxy.setUpdatedAt(LocalDateTime.now());

        proxy = proxyRepository.save(proxy);

        // Validar
        ValidationResult result = validator.validateProxy(proxy);
        if (!result.isValid()) {
            throw new ScriptValidationException(String.join(", ", result.getErrors()));
        }

        return PerformanceScriptProxyDto.fromEntity(proxy);
    }

    /**
     * Establece la configuración HTTP para un script.
     */
    public PerformanceScriptHttpConfigDto setScriptHttpConfig(String scriptId, PerformanceScriptHttpConfigDto configDto, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        if (configDto == null) {
            throw new ScriptValidationException("DTO de configuración HTTP no puede ser nulo");
        }

        // Obtener o crear
        PerformanceScriptHttpConfig config = httpConfigRepository.findByScriptId(scriptId)
            .orElse(PerformanceScriptHttpConfig.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(scriptId)
                .organizationId(organizationId)
                .build());

        config.setTimeoutMs(configDto.getTimeoutMs());
        config.setFollowRedirects(configDto.getFollowRedirects());
        config.setSslVerify(configDto.getSslVerify());
        config.setKeepAlive(configDto.getKeepAlive());
        config.setUpdatedBy(currentUserId);
        config.setUpdatedAt(LocalDateTime.now());

        config = httpConfigRepository.save(config);

        // Validar
        ValidationResult result = validator.validateHttpConfig(config);
        if (!result.isValid()) {
            throw new ScriptValidationException(String.join(", ", result.getErrors()));
        }

        return PerformanceScriptHttpConfigDto.fromEntity(config);
    }

    /**
     * Obtiene la autenticación default de un script (sin valores sensibles).
     */
    @Transactional(readOnly = true)
    public PerformanceScriptAuthDto getScriptAuth(String scriptId, String organizationId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException("Usuario", scriptId);
        }

        return authRepository.findByScriptId(scriptId)
            .map(PerformanceScriptAuthDto::fromEntity)
            .orElse(null);
    }

    /**
     * Obtiene la configuración de proxy de un script (sin password).
     */
    @Transactional(readOnly = true)
    public PerformanceScriptProxyDto getScriptProxy(String scriptId, String organizationId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException("Usuario", scriptId);
        }

        return proxyRepository.findByScriptId(scriptId)
            .map(PerformanceScriptProxyDto::fromEntity)
            .orElse(null);
    }

    /**
     * Obtiene la configuración HTTP de un script.
     */
    @Transactional(readOnly = true)
    public PerformanceScriptHttpConfigDto getScriptHttpConfig(String scriptId, String organizationId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException("Usuario", scriptId);
        }

        return httpConfigRepository.findByScriptId(scriptId)
            .map(PerformanceScriptHttpConfigDto::fromEntity)
            .orElse(null);
    }

    /**
     * Mapea entidad a DTO con estructura jerárquica anidada.
     * Cada step contiene sus propias assertions y extractors filtrados por sourceStepId.
     */
    private PerformanceScriptDto toDto(PerformanceScript script) {
        if (script == null) {
            return null;
        }

        // Obtener todas las variables del script
        List<ScriptVariableDto> variableDtos = variableRepository
                .findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(script.getId(), script.getOrganizationId())
                .stream()
                .map(ScriptVariableDto::fromEntity)
                .collect(Collectors.toList());

        // Convertir steps con sus assertions y extractors anidados
        List<PerformanceScriptStepDto> stepDtos = null;
        if (script.getSteps() != null && !script.getSteps().isEmpty()) {
            stepDtos = script.getSteps().stream().map(step -> {
                PerformanceScriptStepDto stepDto = PerformanceScriptStepDto.fromEntity(step);
                
                // Filtrar assertions para este step específico
                if (script.getAssertions() != null) {
                    System.out.println("DEBUG: Processing step [" + step.getName() + "] (order=" + step.getStepOrder() + ", id=" + step.getId() + "). Total assertions in script: " + script.getAssertions().size());
                    
                    List<PerformanceScriptAssertionDto> stepAssertions = script.getAssertions()
                            .stream()
                            .filter(a -> {
                                boolean matches = a.getSourceStepId() != null && a.getSourceStepId().equals(step.getId());
                                if (!matches && a.getSourceStepId() == null) {
                                    System.out.println("DEBUG: Assertion [" + a.getId() + "] has NULL sourceStepId");
                                }
                                return matches;
                            })
                            .map(PerformanceScriptAssertionDto::fromEntity)
                            .collect(Collectors.toList());
                    
                    System.out.println("DEBUG: Step [" + step.getName() + "]: Found " + stepAssertions.size() + " assertions matching sourceStepId=" + step.getId());
                    
                    stepDto.setAssertions(stepAssertions);
                }
                
                // Filtrar extractors para este step específico
                if (script.getExtractors() != null) {
                    List<PerformanceScriptExtractorDto> stepExtractors = script.getExtractors()
                            .stream()
                            .filter(e -> e.getSourceStepId() != null && e.getSourceStepId().equals(step.getId()))
                            .map(PerformanceScriptExtractorDto::fromEntity)
                            .collect(Collectors.toList());
                    stepDto.setExtractors(stepExtractors);
                }

                // Variables específicas del step (evita duplicar globales en cada request).
                List<ScriptVariableDto> stepVariables = variableDtos.stream()
                    .filter(variable -> step.getId().equals(variable.getStepId()))
                        .collect(Collectors.toList());
                stepDto.setVariables(stepVariables);
                
                return stepDto;
            }).collect(Collectors.toList());
        }

        return PerformanceScriptDto.builder()
            .id(script.getId())
            .name(script.getName())
            .description(script.getDescription())
            .method(script.getMethod())
            .url(script.getUrl())
            .scriptType(script.getScriptType())
            .testMode(script.getTestMode())
            .environmentId(script.getEnvironmentId())
            .collectionId(script.getCollectionId())
            .status(script.getStatus())
            .version(script.getVersion())
            .createdBy(script.getCreatedBy())
            .updatedBy(script.getUpdatedBy())
            .createdAt(script.getCreatedAt())
            .updatedAt(script.getUpdatedAt())
            .deletedAt(script.getDeletedAt())
            .steps(stepDtos)
            .variables(variableDtos)
            .auth(script.getAuth() != null ? PerformanceScriptAuthDto.fromEntity(script.getAuth()) : null)
            .proxy(script.getProxy() != null ? PerformanceScriptProxyDto.fromEntity(script.getProxy()) : null)
            .httpConfig(script.getHttpConfig() != null ? PerformanceScriptHttpConfigDto.fromEntity(script.getHttpConfig()) : null)
            .build();
    }
    /**
     * Borrado cascada de un script de performance.
     */
    public void deleteScriptCascade(String scriptId, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        List<com.performance.scriptsPerformance.entity.PerformanceScriptStep> steps =
            stepRepository.findByScriptIdOrderByStepOrder(scriptId);
        List<com.performance.scriptsPerformance.entity.PerformanceScriptAssertion> assertions =
            assertionRepository.findByScriptId(scriptId);
        List<com.performance.scriptsPerformance.entity.PerformanceScriptExtractor> extractors =
            extractorRepository.findByScriptId(scriptId);
        List<com.performance.scriptsPerformance.entity.PerformanceScriptVariable> variables =
            variableRepository.findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(scriptId, organizationId);
        List<com.performance.scriptsPerformance.entity.PerformanceExecution> executions =
            executionRepository.findByScriptIdOrderByStartedAtDesc(scriptId);

        authRepository.findByScriptId(scriptId).ifPresent(authRepository::delete);
        proxyRepository.findByScriptId(scriptId).ifPresent(proxyRepository::delete);
        httpConfigRepository.findByScriptId(scriptId).ifPresent(httpConfigRepository::delete);

        assertionRepository.deleteAll(assertions);
        extractorRepository.deleteAll(extractors);
        variableRepository.deleteAll(variables);

        for (com.performance.scriptsPerformance.entity.PerformanceExecution execution : executions) {
            List<com.performance.scriptsPerformance.entity.PerformanceExecutionResult> results =
                executionResultRepository.findByExecutionIdOrderByStepOrder(execution.getId());
            executionResultRepository.deleteAll(results);
        }
        executionRepository.deleteAll(executions);
        stepRepository.deleteAll(steps);
        scriptRepository.delete(script);

    }

    /**
     * Duplica un script y toda su configuración/estructura.
     */
    public PerformanceScriptDto duplicateScript(String sourceScriptId, String organizationId, String currentUserId, CreateScriptDto customRequest) {
        PerformanceScript sourceScript = scriptRepository.findActiveById(sourceScriptId)
            .orElseThrow(() -> new ScriptNotFoundException(sourceScriptId));

        if (!sourceScript.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, sourceScriptId);
        }

        String baseName = sourceScript.getName() == null || sourceScript.getName().isBlank()
            ? "script"
            : sourceScript.getName().trim();
        String requestedName = customRequest != null && customRequest.getName() != null
            ? customRequest.getName().trim()
            : null;

        if (requestedName != null && !requestedName.isBlank()) {
            validateUniqueNameForCreate(organizationId, requestedName);
        }

        String initialName = (requestedName != null && !requestedName.isBlank())
            ? requestedName
            : buildDuplicateName(baseName);
        String uniqueName = ensureUniqueScriptName(organizationId, initialName, baseName);

        String newScriptId = UUID.randomUUID().toString();
        PerformanceScript newScript = PerformanceScript.builder()
            .id(newScriptId)
            .name(uniqueName)
            .description(customRequest != null && customRequest.getDescription() != null
                ? customRequest.getDescription()
                : sourceScript.getDescription())
            .method(sourceScript.getMethod())
            .url(sourceScript.getUrl())
            .scriptType(sourceScript.getScriptType())
            .testMode(sourceScript.getTestMode())
            .environmentId(sourceScript.getEnvironmentId())
            .collectionId(sourceScript.getCollectionId())
            .organizationId(organizationId)
            .status(ScriptStatus.DRAFT)
            .version(1)
            .createdBy(currentUserId)
            .updatedBy(currentUserId)
            .build();
        scriptRepository.save(newScript);

        java.util.Map<String, String> stepIdMap = new java.util.HashMap<>();
        List<com.performance.scriptsPerformance.entity.PerformanceScriptStep> sourceSteps =
            stepRepository.findByScriptIdOrderByStepOrder(sourceScriptId);
        for (com.performance.scriptsPerformance.entity.PerformanceScriptStep sourceStep : sourceSteps) {
            String newStepId = UUID.randomUUID().toString();
            stepIdMap.put(sourceStep.getId(), newStepId);
            com.performance.scriptsPerformance.entity.PerformanceScriptStep clonedStep =
                com.performance.scriptsPerformance.entity.PerformanceScriptStep.builder()
                    .id(newStepId)
                    .scriptId(newScriptId)
                    .organizationId(organizationId)
                    .stepOrder(sourceStep.getStepOrder())
                    .name(sourceStep.getName())
                    .description(sourceStep.getDescription())
                    .method(sourceStep.getMethod())
                    .path(sourceStep.getPath())
                    .headersJson(sourceStep.getHeadersJson())
                    .queryParamsJson(sourceStep.getQueryParamsJson())
                    .bodyType(sourceStep.getBodyType())
                    .body(sourceStep.getBody())
                    .enabled(sourceStep.getEnabled())
                    .preScript(sourceStep.getPreScript())
                    .postScript(sourceStep.getPostScript())
                    .createdBy(currentUserId)
                    .updatedBy(currentUserId)
                    .build();
            stepRepository.save(clonedStep);
        }

        List<com.performance.scriptsPerformance.entity.PerformanceScriptAssertion> sourceAssertions = assertionRepository.findByScriptId(sourceScriptId);
        for (com.performance.scriptsPerformance.entity.PerformanceScriptAssertion sourceAssertion : sourceAssertions) {
            assertionRepository.save(com.performance.scriptsPerformance.entity.PerformanceScriptAssertion.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(newScriptId)
                .stepId(sourceAssertion.getStepId() == null ? null : stepIdMap.get(sourceAssertion.getStepId()))
                .organizationId(organizationId)
                .name(sourceAssertion.getName())
                .description(sourceAssertion.getDescription())
                .assertionType(sourceAssertion.getAssertionType())
                .sourceStepId(stepIdMap.getOrDefault(sourceAssertion.getSourceStepId(), sourceAssertion.getSourceStepId()))
                .expression(sourceAssertion.getExpression())
                .expectedValue(sourceAssertion.getExpectedValue())
                .comparator(sourceAssertion.getComparator())
                .build());
        }

        List<com.performance.scriptsPerformance.entity.PerformanceScriptExtractor> sourceExtractors = extractorRepository.findByScriptId(sourceScriptId);
        for (com.performance.scriptsPerformance.entity.PerformanceScriptExtractor sourceExtractor : sourceExtractors) {
            extractorRepository.save(com.performance.scriptsPerformance.entity.PerformanceScriptExtractor.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(newScriptId)
                .stepId(sourceExtractor.getStepId() == null ? null : stepIdMap.get(sourceExtractor.getStepId()))
                .organizationId(organizationId)
                .name(sourceExtractor.getName())
                .description(sourceExtractor.getDescription())
                .extractorType(sourceExtractor.getExtractorType())
                .sourceStepId(sourceExtractor.getSourceStepId() == null ? null : stepIdMap.get(sourceExtractor.getSourceStepId()))
                .expression(sourceExtractor.getExpression())
                .targetVariableName(sourceExtractor.getTargetVariableName())
                .variableName(sourceExtractor.getVariableName())
                .sourcePath(sourceExtractor.getSourcePath())
                .scope(sourceExtractor.getScope())
                .source(sourceExtractor.getSource())
                .isGlobal(sourceExtractor.getIsGlobal())
                .build());
        }

        List<com.performance.scriptsPerformance.entity.PerformanceScriptVariable> sourceVariables =
            variableRepository.findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(sourceScriptId, organizationId);
        for (com.performance.scriptsPerformance.entity.PerformanceScriptVariable sourceVariable : sourceVariables) {
            variableRepository.save(com.performance.scriptsPerformance.entity.PerformanceScriptVariable.builder()
                .id(UUID.randomUUID().toString())
                .scriptId(newScriptId)
                .stepId(sourceVariable.getStepId() == null ? null : stepIdMap.get(sourceVariable.getStepId()))
                .organizationId(organizationId)
                .key(sourceVariable.getKey())
                .value(sourceVariable.getValue())
                .scope(sourceVariable.getScope())
                .createdBy(currentUserId)
                .updatedBy(currentUserId)
                .build());
        }

        return getScriptDetail(newScriptId, organizationId);
    }

    private String ensureUniqueScriptName(String organizationId, String initialName, String baseName) {
        String candidate = initialName;
        int attempts = 0;
        while (scriptRepository.existsActiveByOrganizationAndNormalizedName(organizationId, candidate)) {
            if (++attempts > 50) {
                throw new ScriptValidationException("No se pudo generar un nombre único para el script duplicado");
            }
            candidate = buildDuplicateName(baseName);
        }
        return candidate;
    }

    private void validateUniqueNameForCreate(String organizationId, String candidateName) {
        if (scriptRepository.existsActiveByOrganizationAndNormalizedName(organizationId, candidateName)) {
            throw new ScriptValidationException(DUPLICATE_NAME_MESSAGE);
        }
    }

    private void validateUniqueNameForEdit(String organizationId, String scriptId, String candidateName) {
        if (scriptRepository.existsAnotherActiveByOrganizationAndNormalizedName(organizationId, scriptId, candidateName)) {
            throw new ScriptValidationException(DUPLICATE_NAME_MESSAGE);
        }
    }

    private String buildDuplicateName(String baseName) {
        return baseName + " - copia - " + ThreadLocalRandom.current().nextInt(100000, 1000000);
    }
}
