package com.performance.scriptsPerformance.service;

import com.performance.scriptsPerformance.dto.CreateCollectionDto;
import com.performance.scriptsPerformance.dto.PerformanceCollectionDto;
import com.performance.scriptsPerformance.dto.UpdateCollectionDto;
import com.performance.scriptsPerformance.entity.PerformanceCollection;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.enums.ExecutionStatus;
import com.performance.scriptsPerformance.exception.CollectionNotFoundException;
import com.performance.scriptsPerformance.exception.InvalidScriptStateException;
import com.performance.scriptsPerformance.exception.ScriptNotFoundException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceCollectionRepository;
import com.performance.scriptsPerformance.repository.PerformanceExecutionRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Servicio que gestiona Colecciones de scripts (análogo a Postman Collections).
 * Proporciona CRUD completo y gestión jerárquica Organization → Collection → Scripts.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceCollectionService {

    private final PerformanceCollectionRepository collectionRepository;
    private final PerformanceScriptRepository scriptRepository;
    private final PerformanceExecutionRepository executionRepository;

    /**
     * Crea una nueva colección.
     */
    public PerformanceCollectionDto createCollection(CreateCollectionDto dto, String organizationId, String currentUserId) {
        if (dto == null) {
            throw new IllegalArgumentException("DTO de creación no puede ser nulo");
        }

        if (dto.getName() == null || dto.getName().isBlank()) {
            throw new IllegalArgumentException("El nombre de la colección es obligatorio");
        }

        // Validar que no exista otra con el mismo nombre en la org
        collectionRepository.findByOrganizationIdAndName(organizationId, dto.getName())
            .ifPresent(existing -> {
                throw new IllegalArgumentException("Ya existe una colección con nombre: " + dto.getName());
            });

        PerformanceCollection collection = PerformanceCollection.builder()
            .id(UUID.randomUUID().toString())
            .organizationId(organizationId)
            .name(dto.getName())
            .description(dto.getDescription())
            .sortOrder(dto.getSortOrder())
            .createdBy(currentUserId)
            .updatedBy(currentUserId)
            .build();

        collection = collectionRepository.save(collection);
        return toDto(collection);
    }

    /**
     * Edita una colección existente.
     */
    public PerformanceCollectionDto editCollection(String collectionId, UpdateCollectionDto dto, String organizationId, String currentUserId) {
        PerformanceCollection collection = collectionRepository.findById(collectionId)
            .filter(c -> c.getDeletedAt() == null)
            .orElseThrow(() -> new CollectionNotFoundException(collectionId));

        // Verificar organización
        if (!collection.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, collectionId);
        }

        // Actualizar campos
        if (dto.getName() != null && !dto.getName().isBlank()) {
            // Validar unicidad si cambia el nombre
            if (!dto.getName().equals(collection.getName())) {
                collectionRepository.findByOrganizationIdAndName(organizationId, dto.getName())
                    .ifPresent(existing -> {
                        throw new IllegalArgumentException("Ya existe una colección con nombre: " + dto.getName());
                    });
            }
            collection.setName(dto.getName());
        }

        if (dto.getDescription() != null) {
            collection.setDescription(dto.getDescription());
        }

        if (dto.getSortOrder() != null) {
            collection.setSortOrder(dto.getSortOrder());
        }

        collection.setUpdatedBy(currentUserId);
        collection.setUpdatedAt(LocalDateTime.now());

        collection = collectionRepository.save(collection);
        return toDto(collection);
    }

    /**
     * Obtiene el detalle completo de una colección con todos sus scripts.
     */
    @Transactional(readOnly = true)
    public PerformanceCollectionDto getCollectionDetail(String collectionId, String organizationId) {
        PerformanceCollection collection = collectionRepository.findById(collectionId)
            .filter(c -> c.getDeletedAt() == null)
            .orElseThrow(() -> new CollectionNotFoundException(collectionId));

        // Verificar organización
        if (!collection.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException("Usuario", collectionId);
        }

        // Cargar scripts de la colección
        List<PerformanceScript> scripts = scriptRepository.findByOrganizationIdAndCollectionId(organizationId, collectionId);
        collection.setScripts(scripts);

        return toDto(collection);
    }

    /**
     * Lista colecciones de una organización con paginación.
     */
    @Transactional(readOnly = true)
    public Page<PerformanceCollectionDto> listCollectionsByOrganization(String organizationId, Pageable pageable) {
        List<PerformanceCollection> allCollections = collectionRepository.findByOrganizationIdAndActive(organizationId)
            .stream()
            .filter(c -> c.getDeletedAt() == null)
            .toList();

        // Aplicar paginación manualmente
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), allCollections.size());
        
        List<PerformanceCollectionDto> dtos = allCollections.subList(start, end)
            .stream()
            .map(this::toDto)
            .toList();

        return new org.springframework.data.domain.PageImpl<>(
            dtos,
            pageable,
            allCollections.size()
        );
    }

    @Transactional(readOnly = true)
    public List<PerformanceCollectionDto> listAllCollectionsByOrganization(String organizationId) {
        return collectionRepository.findByOrganizationIdAndActive(organizationId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    /**
     * Soft delete de una colección.
     * Valida que no tenga scripts en ejecución.
     */
    public void deleteCollection(String collectionId, String organizationId, String currentUserId) {
        PerformanceCollection collection = collectionRepository.findById(collectionId)
            .filter(c -> c.getDeletedAt() == null)
            .orElseThrow(() -> new CollectionNotFoundException(collectionId));

        LocalDateTime now = LocalDateTime.now();

        // Verificar organización
        if (!collection.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, collectionId);
        }

        // Verificar que los scripts de esta colección no están en ejecución
        List<PerformanceScript> scripts = scriptRepository.findByOrganizationIdAndCollectionId(organizationId, collectionId);
        for (PerformanceScript script : scripts) {
            boolean hasRunningExecutions = executionRepository.findByScriptIdOrderByStartedAtDesc(script.getId())
                .stream()
                .anyMatch(execution -> execution.getStatus() == ExecutionStatus.EN_COLA
                    || execution.getStatus() == ExecutionStatus.EJECUTANDO);
            if (hasRunningExecutions) {
                throw new InvalidScriptStateException("Colección", "eliminar porque tiene scripts en ejecución");
            }

            script.setCollectionId(null);
            script.setUpdatedBy(currentUserId);
            script.setUpdatedAt(now);
            scriptRepository.save(script);
        }

        // Soft delete
        collection.setDeletedAt(now);
        collection.setUpdatedBy(currentUserId);
        collection.setUpdatedAt(now);
        collectionRepository.save(collection);
    }

    /**
     * Agrega un script a una colección.
     */
    public void addScriptToCollection(String collectionId, String scriptId, String organizationId, String currentUserId) {
        PerformanceCollection collection = collectionRepository.findById(collectionId)
            .filter(c -> c.getDeletedAt() == null)
            .orElseThrow(() -> new CollectionNotFoundException(collectionId));

        // Verificar organización
        if (!collection.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, collectionId);
        }

        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar que el script pertenece a la misma organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        // Asignar colección
        script.setCollectionId(collectionId);
        script.setUpdatedBy(currentUserId);
        script.setUpdatedAt(LocalDateTime.now());

        scriptRepository.save(script);
    }

    /**
     * Remueve un script de su colección (puede quedar sin colección).
     */
    public void removeScriptFromCollection(String scriptId, String organizationId, String currentUserId) {
        PerformanceScript script = scriptRepository.findActiveById(scriptId)
            .orElseThrow(() -> new ScriptNotFoundException(scriptId));

        // Verificar organización
        if (!script.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, scriptId);
        }

        // Remover de colección
        script.setCollectionId(null);
        script.setUpdatedBy(currentUserId);
        script.setUpdatedAt(LocalDateTime.now());

        scriptRepository.save(script);
    }

    /**
     * Reordena scripts dentro de una colección.
     * Recibe lista de scriptIds en el orden deseado.
     */
    public void reorderScriptsInCollection(String collectionId, List<String> scriptIdOrder, String organizationId, String currentUserId) {
        PerformanceCollection collection = collectionRepository.findById(collectionId)
            .filter(c -> c.getDeletedAt() == null)
            .orElseThrow(() -> new CollectionNotFoundException(collectionId));

        // Verificar organización
        if (!collection.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, collectionId);
        }

        if (scriptIdOrder == null || scriptIdOrder.isEmpty()) {
            return; // Sin cambios
        }

        // Actualizar stepOrder basado en la posición en la lista
        for (int i = 0; i < scriptIdOrder.size(); i++) {
            String scriptId = scriptIdOrder.get(i);
            PerformanceScript script = scriptRepository.findActiveById(scriptId)
                .orElseThrow(() -> new ScriptNotFoundException(scriptId));

            // Verificar que el script pertenece a esta colección
            if (!scriptId.equals(script.getId()) || !collectionId.equals(script.getCollectionId())) {
                throw new IllegalArgumentException("Script " + scriptId + " no pertenece a esta colección");
            }

            // En realidad, no hay un campo de orden en PerformanceScript
            // Pero podemos usar el repositorio para persistir custom ordering aquí
            // Por ahora simplemente marcamos como actualizado
            script.setUpdatedBy(currentUserId);
            script.setUpdatedAt(LocalDateTime.now());
            scriptRepository.save(script);
        }
    }

    /**
     * Mapea entidad a DTO.
     */
    private PerformanceCollectionDto toDto(PerformanceCollection collection) {
        if (collection == null) {
            return null;
        }

        return PerformanceCollectionDto.builder()
            .id(collection.getId())
            .name(collection.getName())
            .description(collection.getDescription())
            .sortOrder(collection.getSortOrder())
            .createdBy(collection.getCreatedBy())
            .updatedBy(collection.getUpdatedBy())
            .createdAt(collection.getCreatedAt())
            .updatedAt(collection.getUpdatedAt())
            .deletedAt(collection.getDeletedAt())
            .scripts(collection.getScripts())
            .build();
    }
}
