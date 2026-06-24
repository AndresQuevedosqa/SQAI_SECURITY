package com.kraken.services.v1;

import com.kraken.dto.requests.v1.UserRequestDTO;
import com.kraken.dto.requests.v1.UserUpdateRequestDTO;
import com.kraken.dto.responses.v1.UserResponseDTO;
import java.util.List;
/**
 * Interfaz de servicio para la gestión de usuarios
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones CRUD (crear, leer, actualizar y eliminar) sobre los usuarios del sistema,
 * así como la asignación y eliminación de roles.

 * Esta interfaz asegura consistencia en la definición de operaciones sobre usuarios, separando el contrato de la implementación y facilitando la extensibilidad y el mantenimiento del sistema.
 */

public interface UserServiceInterface {
    UserResponseDTO createUser(UserRequestDTO userDTO);
    UserResponseDTO getUserById(String id);
    List<UserResponseDTO> getAllUsers();
    List<UserResponseDTO> getAllUsers(String word, Boolean active, String roleId);
    UserResponseDTO updateUser(String id, UserRequestDTO userDTO);
    UserResponseDTO updatePatchUser(String id, UserUpdateRequestDTO userDTO);
    void deleteUser(String id);
    UserResponseDTO addRoleToUser(String userId, String roleId);
    UserResponseDTO removeRoleFromUser(String userId, String roleId);
    // UserResponseDTO findUserByUsername(String username);
    // UserResponseDTO findUserByEmail(String email);
}