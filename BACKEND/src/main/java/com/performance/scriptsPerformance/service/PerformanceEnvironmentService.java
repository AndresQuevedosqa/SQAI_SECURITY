package com.performance.scriptsPerformance.service;

import com.performance.scriptsPerformance.dto.CreateEnvironmentDto;
import com.performance.scriptsPerformance.dto.CreateEnvironmentVariableDto;
import com.performance.scriptsPerformance.dto.PerformanceEnvironmentDto;
import com.performance.scriptsPerformance.dto.PerformanceEnvironmentVariableDto;
import com.performance.scriptsPerformance.dto.UpdateEnvironmentDto;
import com.performance.scriptsPerformance.dto.UpdateEnvironmentVariableDto;
import com.performance.scriptsPerformance.entity.PerformanceEnvironment;
import com.performance.scriptsPerformance.entity.PerformanceEnvironmentVariable;
import com.performance.scriptsPerformance.exception.EnvironmentNotFoundException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.exception.VariableNotFoundException;
import com.performance.scriptsPerformance.repository.PerformanceEnvironmentRepository;
import com.performance.scriptsPerformance.repository.PerformanceEnvironmentVariableRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Servicio que gestiona Ambientes (Environments) análogo a Postman Environments.
 * Proporciona CRUD completo, gestión de variables y resolución dinámica.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceEnvironmentService {

    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\$\\{([^}]+)\\}");

    private final PerformanceEnvironmentRepository environmentRepository;
    private final PerformanceEnvironmentVariableRepository variableRepository;
    private final PerformanceScriptRepository scriptRepository;

    /**
     * Crea un nuevo ambiente.
     */
    public PerformanceEnvironmentDto createEnvironment(CreateEnvironmentDto dto, String collectionId, String organizationId, String currentUserId) {
        if (dto == null || dto.getName() == null || dto.getName().isBlank()) {
            throw new IllegalArgumentException("El nombre del ambiente es obligatorio");
        }

        // Validar unicidad dentro de la colección
        environmentRepository.findByOrganizationIdAndName(organizationId, dto.getName())
            .ifPresent(existing -> {
                throw new IllegalArgumentException("Ya existe un ambiente con nombre: " + dto.getName());
            });

        PerformanceEnvironment environment = PerformanceEnvironment.builder()
            .id(UUID.randomUUID().toString())
            .collectionId(collectionId)
            .organizationId(organizationId)
            .name(dto.getName())
            .description(dto.getDescription())
            .baseUrl(dto.getBaseUrl())
            .createdBy(currentUserId)
            .updatedBy(currentUserId)
            .build();

        environment = environmentRepository.save(environment);
        return toDto(environment);
    }

    /**
     * Edita un ambiente existente.
     */
    public PerformanceEnvironmentDto editEnvironment(String environmentId, UpdateEnvironmentDto dto, String organizationId, String currentUserId) {
        PerformanceEnvironment environment = environmentRepository.findActiveById(environmentId)
            .orElseThrow(() -> new EnvironmentNotFoundException(environmentId));

        // Verificar organización
        if (!environment.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, environmentId);
        }

        // Actualizar campos
        if (dto.getName() != null && !dto.getName().isBlank()) {
            if (!dto.getName().equals(environment.getName())) {
                environmentRepository.findByOrganizationIdAndName(organizationId, dto.getName())
                    .ifPresent(existing -> {
                        throw new IllegalArgumentException("Ya existe un ambiente con nombre: " + dto.getName());
                    });
            }
            environment.setName(dto.getName());
        }

        if (dto.getDescription() != null) {
            environment.setDescription(dto.getDescription());
        }

        if (dto.getBaseUrl() != null) {
            environment.setBaseUrl(dto.getBaseUrl());
        }

        environment.setUpdatedBy(currentUserId);
        environment.setUpdatedAt(LocalDateTime.now());

        environment = environmentRepository.save(environment);
        return toDto(environment);
    }

    /**
     * Obtiene el detalle completo de un ambiente con todas sus variables.
     */
    @Transactional(readOnly = true)
    public PerformanceEnvironmentDto getEnvironmentDetail(String environmentId, String organizationId) {
        PerformanceEnvironment environment = environmentRepository.findActiveById(environmentId)
            .orElseThrow(() -> new EnvironmentNotFoundException(environmentId));

        // Verificar organización
        if (!environment.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException("Usuario", environmentId);
        }

        // Cargar variables
        List<PerformanceEnvironmentVariable> variables = variableRepository.findByEnvironmentId(environmentId);
        environment.setVariables(variables);

        return toDto(environment);
    }

    /**
     * Lista ambientes de una organización.
     */
    @Transactional(readOnly = true)
    public List<PerformanceEnvironmentDto> listEnvironmentsByOrganization(String organizationId) {
        // Cargar todos los ambientes y filtrar los activos (sin soft delete)
        // Nota: En una implementación más robusta, se crearía un método en el repositorio
        return environmentRepository.findAll()
            .stream()
            .filter(e -> e.getOrganizationId().equals(organizationId) && e.getDeletedAt() == null)
            .map(this::toDto)
            .toList();
    }

    /**
     * Soft delete de un ambiente.
     * Valida que no esté siendo usado por scripts.
     */
    public void deleteEnvironment(String environmentId, String organizationId, String currentUserId) {
        PerformanceEnvironment environment = environmentRepository.findActiveById(environmentId)
            .orElseThrow(() -> new EnvironmentNotFoundException(environmentId));

        // Verificar organización
        if (!environment.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, environmentId);
        }

        // Validar que no está siendo usado (simplificado, puede mejorarse con count query)
        // TODO: Validar que no hay scripts usando este ambiente

        // Soft delete
        environment.setDeletedAt(LocalDateTime.now());
        environmentRepository.save(environment);
    }

    /**
     * Agrega una variable a un ambiente.
     */
    public PerformanceEnvironmentVariableDto addVariableToEnvironment(String environmentId, CreateEnvironmentVariableDto dto, String organizationId, String currentUserId) {
        PerformanceEnvironment environment = environmentRepository.findActiveById(environmentId)
            .orElseThrow(() -> new EnvironmentNotFoundException(environmentId));

        // Verificar organización
        if (!environment.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, environmentId);
        }

        if (dto == null || dto.getVariableName() == null || dto.getVariableName().isBlank()) {
            throw new IllegalArgumentException("El nombre de la variable es obligatorio");
        }

        // Validar unicidad dentro del ambiente
        variableRepository.findByEnvironmentIdAndVariableName(environmentId, dto.getVariableName())
            .ifPresent(existing -> {
                throw new IllegalArgumentException("Ya existe variable con nombre: " + dto.getVariableName());
            });

        PerformanceEnvironmentVariable variable = PerformanceEnvironmentVariable.builder()
            .id(UUID.randomUUID().toString())
            .environmentId(environmentId)
            .organizationId(organizationId)
            .variableName(dto.getVariableName())
            .variableValue(dto.getVariableValue())
            .isSecret(dto.getIsSecret() != null ? dto.getIsSecret() : false)
            .build();

        variable = variableRepository.save(variable);
        return PerformanceEnvironmentVariableDto.fromEntity(variable);
    }

    /**
     * Actualiza el valor de una variable existente.
     */
    public PerformanceEnvironmentVariableDto updateVariable(String variableId, UpdateEnvironmentVariableDto dto, String organizationId, String currentUserId) {
        PerformanceEnvironmentVariable variable = variableRepository.findById(variableId)
            .filter(v -> v.getDeletedAt() == null)
            .orElseThrow(() -> new VariableNotFoundException(variableId));

        // Verificar organización
        if (!variable.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, variableId);
        }

        if (dto.getVariableValue() != null) {
            variable.setVariableValue(dto.getVariableValue());
        }

        if (dto.getIsSecret() != null) {
            variable.setIsSecret(dto.getIsSecret());
        }

        variable.setUpdatedAt(LocalDateTime.now());
        variable = variableRepository.save(variable);

        return PerformanceEnvironmentVariableDto.fromEntity(variable);
    }

    /**
     * Elimina una variable de un ambiente.
     */
    public void removeVariable(String variableId, String organizationId, String currentUserId) {
        PerformanceEnvironmentVariable variable = variableRepository.findById(variableId)
            .filter(v -> v.getDeletedAt() == null)
            .orElseThrow(() -> new VariableNotFoundException(variableId));

        // Verificar organización
        if (!variable.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, variableId);
        }

        // Soft delete
        variable.setDeletedAt(LocalDateTime.now());
        variableRepository.save(variable);
    }

    /**
     * Resuelve variables dinámicas en un template string.
     * Reemplaza ${variableName} con valores del ambiente.
     */
    @Transactional(readOnly = true)
    public String resolveEnvironmentVariables(String environmentId, String templateString, String organizationId) {
        if (templateString == null || templateString.isBlank()) {
            return templateString;
        }

        PerformanceEnvironment environment = environmentRepository.findActiveById(environmentId)
            .orElseThrow(() -> new EnvironmentNotFoundException(environmentId));

        // Verificar organización
        if (!environment.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException("Usuario", environmentId);
        }

        String result = templateString;
        Matcher matcher = VARIABLE_PATTERN.matcher(templateString);

        while (matcher.find()) {
            String variableName = matcher.group(1);
            
            // Buscar la variable en el ambiente
            Optional<PerformanceEnvironmentVariable> variable = variableRepository.findByEnvironmentIdAndVariableName(environmentId, variableName);
            
            if (variable.isPresent()) {
                String value = variable.get().getVariableValue();
                if (value != null) {
                    result = result.replace("${" + variableName + "}", value);
                }
            }
        }

        return result;
    }

    /**
     * Valida que todas las variables referenciadas en un template existan en el ambiente.
     */
    @Transactional(readOnly = true)
    public boolean validateEnvironmentVariables(String environmentId, String templateString, String organizationId) {
        if (templateString == null || templateString.isBlank()) {
            return true;
        }

        PerformanceEnvironment environment = environmentRepository.findActiveById(environmentId)
            .orElseThrow(() -> new EnvironmentNotFoundException(environmentId));

        // Verificar organización
        if (!environment.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException("Usuario", environmentId);
        }

        Matcher matcher = VARIABLE_PATTERN.matcher(templateString);
        while (matcher.find()) {
            String variableName = matcher.group(1);
            
            Optional<PerformanceEnvironmentVariable> variable = variableRepository.findByEnvironmentIdAndVariableName(environmentId, variableName);
            
            if (variable.isEmpty()) {
                return false; // Variable no encontrada
            }
        }

        return true; // Todas las variables existen
    }

    /**
     * Obtiene una variable específica por nombre en un ambiente.
     */
    @Transactional(readOnly = true)
    public PerformanceEnvironmentVariableDto getVariableByName(String environmentId, String variableName, String organizationId) {
        PerformanceEnvironmentVariable variable = variableRepository.findByEnvironmentIdAndVariableName(environmentId, variableName)
            .orElseThrow(() -> new VariableNotFoundException("Variable no encontrada: " + variableName));

        // Verificar organización
        if (!variable.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException("Usuario", variableName);
        }

        return PerformanceEnvironmentVariableDto.fromEntity(variable);
    }

    /**
     * Mapea entidad a DTO.
     */
    private PerformanceEnvironmentDto toDto(PerformanceEnvironment environment) {
        if (environment == null) {
            return null;
        }

        List<PerformanceEnvironmentVariableDto> variables = environment.getVariables() != null
            ? environment.getVariables().stream()
                .map(PerformanceEnvironmentVariableDto::fromEntity)
                .toList()
            : List.of();

        return PerformanceEnvironmentDto.builder()
            .id(environment.getId())
            .name(environment.getName())
            .description(environment.getDescription())
            .baseUrl(environment.getBaseUrl())
            .createdBy(environment.getCreatedBy())
            .updatedBy(environment.getUpdatedBy())
            .createdAt(environment.getCreatedAt())
            .updatedAt(environment.getUpdatedAt())
            .deletedAt(environment.getDeletedAt())
            .variables(variables)
            .build();
    }
}
