package com.kraken.services.v1;

import com.kraken.dto.requests.v1.PermissionRequestDTO;
import com.kraken.dto.responses.v1.PermissionResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.Permission;
import com.kraken.repositories.PermissionRepository;
import com.kraken.utilities.DTOMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;
/**
 * Servicio para la gestión de permisos
 * Este servicio actúa como puente entre la capa de repositorios y los controladores,
 * encapsulando la lógica de negocio y asegurando que las operaciones sobre permisos
 * se realicen de manera consistente y segura.
 */

@Service
@RequiredArgsConstructor
public class PermissionService implements PermissionServiceInterface {
    
    private final PermissionRepository permissionRepository;
    private final DTOMapper mapper;

    @Override
    @Transactional
    public PermissionResponseDTO createPermission(PermissionRequestDTO permissionDTO) {
        if (permissionRepository.existsByCode(permissionDTO.getCode())) {
            throw new IllegalArgumentException("Permission code already exists");
        }

        Permission permission = mapper.toPermission(permissionDTO);
        Permission savedPermission = permissionRepository.save(permission);
        return mapper.toPermissionResponseDTO(savedPermission);
    }

    @Override
    @Transactional(readOnly = true)
    public PermissionResponseDTO getPermissionById(String id) {
        Permission permission = permissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", id));
        return mapper.toPermissionResponseDTO(permission);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PermissionResponseDTO> getAllPermissions() {
        return permissionRepository.findAll().stream()
                .map(mapper::toPermissionResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PermissionResponseDTO updatePermission(String id, PermissionRequestDTO permissionDTO) {
        Permission existingPermission = permissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Permission", "id", id));

        mapper.updatePermissionFromDTO(permissionDTO, existingPermission);
        Permission updatedPermission = permissionRepository.save(existingPermission);
        return mapper.toPermissionResponseDTO(updatedPermission);
    }

    @Override
    @Transactional
    public void deletePermission(String id) {
        if (!permissionRepository.existsById(id)) {
            throw new ResourceNotFoundException("Permission", "id", id);
        }
        permissionRepository.deleteById(id);
    }
}