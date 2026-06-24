package com.kraken.services.v1;

import com.kraken.dto.requests.v1.PermissionRequestDTO;
import com.kraken.dto.responses.v1.PermissionResponseDTO;
import java.util.List;
/**
 * Interfaz de servicio para la gestión de permisos
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar
 * las operaciones de negocio relacionadas con los permisos del sistema.
 */

public interface PermissionServiceInterface {
    PermissionResponseDTO createPermission(PermissionRequestDTO permissionDTO);
    PermissionResponseDTO getPermissionById(String id);
    List<PermissionResponseDTO> getAllPermissions();
    PermissionResponseDTO updatePermission(String id, PermissionRequestDTO permissionDTO);
    void deletePermission(String id);
}