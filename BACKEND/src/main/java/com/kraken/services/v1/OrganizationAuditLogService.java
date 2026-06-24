package com.kraken.services.v1;

import com.kraken.dto.responses.v1.OrganizationAuditLogCreatedByFilterResponseDTO.CreatedByOptionDTO;
import com.kraken.models.OrganizationAuditLog;
import com.kraken.models.User;
import com.kraken.repositories.OrganizationAuditLogRepository;
import com.kraken.repositories.UserRepository;
import com.kraken.utilities.LoggerUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;


/**
 * Servicio para la gestión de registros de auditoría de organizaciones.
 * Proporciona operaciones para crear, consultar y filtrar registros de auditoría.
 */
@Service
@RequiredArgsConstructor
public class OrganizationAuditLogService {

    private final OrganizationAuditLogRepository repository;
    private final UserRepository userRepository;

    /**
     * Registra una acción de auditoría para una organización.
     * 
     * @param organizationId ID de la organización
     * @param action Tipo de acción (CREATE, UPDATE, DELETE)
     * @param userId ID del usuario que realiza la acción
     * @param details Detalles adicionales en formato JSON
     * @return El registro de auditoría creado
     */
    @Transactional
    public OrganizationAuditLog logAction(String organizationId, String action, String userId, String details) {
        OrganizationAuditLog log = OrganizationAuditLog.builder()
                .organizationId(organizationId)
                .action(action)
                .createdBy(userId)
                .details(details)
                .build();
        
        OrganizationAuditLog saved = repository.save(log);
        LoggerUtil.info("Organization audit log created: org=" + organizationId + ", action=" + action + ", user=" + userId);
        return saved;
    }

    /**
     * Obtiene el histórico de auditoría para una organización.
     * 
     * @param organizationId ID de la organización
     * @param pageable Información de paginación
     * @return Página de registros de auditoría
     */
    @Transactional(readOnly = true)
    public Page<OrganizationAuditLog> getAuditHistory(String organizationId, Pageable pageable) {
        return repository.findByOrganizationId(organizationId, pageable);
    }

    /**
     * Obtiene registros de auditoría con filtros aplicados.
     * 
     * @param organizationId ID de la organización
     * @param action Tipo de acción (opcional)
     * @param fromDate Fecha de inicio (opcional)
     * @param toDate Fecha de fin (opcional)
     * @param pageable Información de paginación
     * @return Página de registros de auditoría filtrados
     */
    @Transactional(readOnly = true)
    public Page<OrganizationAuditLog> getAuditHistoryFiltered(
            String organizationId,
            String action,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            Pageable pageable) {
        return repository.findByFilters(organizationId, action, fromDate, toDate, pageable);
    }

    /**
     * Obtiene registros de auditoría por usuario.
     * 
     * @param userId ID del usuario
     * @param pageable Información de paginación
     * @return Página de registros de auditoría del usuario
     */
    @Transactional(readOnly = true)
    public Page<OrganizationAuditLog> getAuditHistoryByUser(String userId, Pageable pageable) {
        return repository.findByCreatedBy(userId, pageable);
    }

    /**
     * Obtiene el último registro de auditoría para una organización.
     * 
     * @param organizationId ID de la organización
     * @return Último registro de auditoría o null si no existe
     */
    @Transactional(readOnly = true)
    public OrganizationAuditLog getLastAuditEntry(String organizationId) {
        return repository.findLastByOrganizationId(organizationId);
    }

    /**
     * Resuelve el nombre completo asociado al created_by dentro del contexto de una organización.
     *
     * @param organizationId ID de organización resuelto desde sesión
     * @param createdBy ID del usuario usado en el filtro created_by
     * @return Nombre completo del usuario o el propio createdBy si no se encuentra
     */
    @Transactional(readOnly = true)
    public String resolveCreatedByName(String organizationId, String createdBy) {
        if (organizationId == null || organizationId.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "organizationId inválido");
        }
        if (createdBy == null || createdBy.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "createdBy es obligatorio");
        }

        if (!repository.existsByOrganizationIdAndCreatedBy(organizationId.trim(), createdBy.trim())) {
            return createdBy;
        }

        return userRepository.findByIdAndDeletedAtIsNull(createdBy.trim())
                .map(user -> resolveUserDisplayName(user, createdBy.trim()))
                .orElse(createdBy.trim());
    }

    /**
     * Obtiene valores para filtro created_by como nombres de usuario en la organización activa.
     *
     * @param organizationId ID de la organización activa (sesión)
     * @param createdByFilter Filtro opcional por nombre (contains, case-insensitive)
     * @return Lista de nombres para el filtro created_by
     */
    @Transactional(readOnly = true)
    public List<CreatedByOptionDTO> getCreatedByFilterValues(String organizationId, String createdByFilter) {
        if (organizationId == null || organizationId.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "organizationId inválido");
        }

        String normalizedOrganizationId = organizationId.trim();
        String normalizedFilter = createdByFilter == null ? null : createdByFilter.trim().toLowerCase(Locale.ROOT);

        // Siempre inicia desde todos los logs de la org de sesión para evitar respuestas truncadas.
        List<OrganizationAuditLog> logs = repository.findByOrganizationIdOrderByCreatedAtDesc(normalizedOrganizationId);

        if (logs.isEmpty()) {
            return List.of();
        }

        List<String> createdByIds = logs.stream()
                .map(OrganizationAuditLog::getCreatedBy)
                .filter(value -> value != null && !value.isBlank())
                .distinct()
                .toList();

        Map<String, User> usersById = userRepository.findAllById(createdByIds).stream()
                .filter(user -> user.getDeletedAt() == null)
                .collect(Collectors.toMap(User::getId, Function.identity(), (left, right) -> left));

        return logs.stream()
                .map(log -> {
                    String createdById = log.getCreatedBy();
                    String displayName = resolveUserDisplayName(usersById.get(createdById), createdById);
                    return new CreatedByOptionDTO(
                            createdById,
                            displayName,
                            log.getAction(),
                            log.getDetails(),
                            log.getCreatedAt()
                    );
                })
                .filter(option -> matchesCreatedByFilter(option, normalizedFilter))
                .toList();
    }

    private boolean matchesCreatedByFilter(CreatedByOptionDTO option, String normalizedFilter) {
        if (normalizedFilter == null || normalizedFilter.isBlank()) {
            return true;
        }
        String id = option.id() == null ? "" : option.id().toLowerCase(Locale.ROOT);
        String name = option.name() == null ? "" : option.name().toLowerCase(Locale.ROOT);
        return id.contains(normalizedFilter) || name.contains(normalizedFilter);
    }

    private String resolveUserDisplayName(User user, String fallbackValue) {
        if (user == null) {
            return fallbackValue;
        }
        if (user.getProfile() != null) {
            String first = user.getProfile().getFirstName();
            String last = user.getProfile().getLastName();
            if (first != null && last != null) {
                return (first + " " + last).trim();
            }
            if (first != null && !first.isBlank()) {
                return first;
            }
        }
        if (user.getUsername() != null && !user.getUsername().isBlank()) {
            return user.getUsername();
        }
        return fallbackValue;
    }
}
