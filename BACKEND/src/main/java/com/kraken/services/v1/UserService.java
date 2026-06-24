package com.kraken.services.v1;

import com.kraken.dto.requests.v1.UserRequestDTO;
import com.kraken.dto.requests.v1.UserUpdateRequestDTO;
import com.kraken.dto.responses.v1.UserResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.exceptions.DuplicateResourceException;
import com.kraken.models.*;
import com.kraken.repositories.*;
// import com.kraken.services.v1.UserServiceInterface;
import com.kraken.utilities.DTOMapper;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService implements UserServiceInterface {
    private final UserRepository userRepository;
    // private final UserProfileRepository userProfileRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final DTOMapper mapper;

    @Override
    @Transactional
    public UserResponseDTO createUser(UserRequestDTO userDTO) {
        if (userRepository.existsByUsername(userDTO.getUsername())) {
            throw new IllegalArgumentException("Username already exists");
        }
        if (userRepository.existsByEmail(userDTO.getEmail())) {
            throw new IllegalArgumentException("Email already exists");
        }

        User user = mapper.toUser(userDTO);
        user.setPassword(passwordEncoder.encode(userDTO.getPassword()));
        
        // Asignar rol por defecto
        Role userRole = roleRepository.findById(userDTO.getRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("Default role not found"));
        user.getRoles().add(userRole);

        User savedUser = userRepository.save(user);
        
        // Crear perfil
        // UserProfile profile = UserProfile.builder()
        //         // .id(UUID.randomUUID())
        //         .user(savedUser)
        //         .firstName(userDTO.getFirstName())
        //         .lastName(userDTO.getLastName())
        //         .build();
        // userProfileRepository.save(profile);

        return mapper.toUserResponseDTO(savedUser);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponseDTO getUserById(String id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return mapper.toUserResponseDTO(user);
    }

    @Override
    @Transactional
    public UserResponseDTO removeRoleFromUser(String userId, String roleId) {
        // 1. Buscar el usuario
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        // 2. Buscar el rol a eliminar
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));
        
        // 3. Verificar si el usuario tiene el rol asignado
        if (!user.getRoles().contains(role)) {
            throw new IllegalArgumentException("El usuario no tiene asignado este rol");
        }
        
        // 4. Verificar si es un rol de sistema (opcional, según tus requisitos)
        // if (role.isSystem()) {
        //     throw new IllegalStateException("No se puede eliminar un rol de sistema");
        // }
        
        // 5. Eliminar el rol del usuario
        user.getRoles().remove(role);
        
        // 6. Guardar los cambios
        User updatedUser = userRepository.save(user);
        
        // 7. Retornar el usuario actualizado
        return mapper.toUserResponseDTO(updatedUser);
    }

@Override
    @Transactional(readOnly = true)
    public List<UserResponseDTO> getAllUsers() {
        return getAllUsers(null, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponseDTO> getAllUsers(String word, Boolean active, String roleId) {
        List<User> users;
        
        if (word != null || active != null || roleId != null) {
            // Si hay filtros, usar el método optimizado con filtros
            users = userRepository.findUsersWithFiltersOptimized(word, active, roleId);
        } else {
            // Si no hay filtros, usar el método optimizado
            users = userRepository.findAllUsersOptimized();
        }
        
        return users.stream()
                .map(mapper::toUserResponseDTO)
                .collect(Collectors.toList());
        
        // Para paginación (opcional):
        // public Page<UserResponseDTO> getAllUsers(Pageable pageable) {
        //     return userRepository.findAll(pageable)
        //             .map(mapper::toUserResponseDTO);
        // }
    }

    @Override
    @Transactional
    public UserResponseDTO updateUser(String id, UserRequestDTO userDTO) {
        User existingUser = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        // Validar unicidad de email si cambió
        if (!existingUser.getEmail().equals(userDTO.getEmail())) {
            if (userRepository.existsByEmail(userDTO.getEmail())) {
                throw new DuplicateResourceException("Email already exists");
            }
        }

        existingUser.getRoles().clear();

        Role userRole = roleRepository.findById(userDTO.getRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("Default role not found"));
        existingUser.getRoles().add(userRole);

        mapper.updateUserFromDTO(userDTO, existingUser);
        
        // Actualizar perfil si existe
        // if (existingUser.getProfile() != null) {
        //     mapper.updateUserProfileFromDTO(userDTO, existingUser.getProfile());
        //     userProfileRepository.save(existingUser.getProfile());
        // }

        existingUser.setPassword(passwordEncoder.encode(userDTO.getPassword()));

        User updatedUser = userRepository.save(existingUser);
        return mapper.toUserResponseDTO(updatedUser);
    }

    public UserResponseDTO updatePatchUser(String userId, UserUpdateRequestDTO updateDTO) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new EntityNotFoundException("User not found"));

        if (updateDTO.getUsername() != null) {
            user.setUsername(updateDTO.getUsername());
        }

        if (updateDTO.getEmail() != null) {
            user.setEmail(updateDTO.getEmail());
        }

        if (updateDTO.getPassword() != null) {
            user.setPassword(passwordEncoder.encode(updateDTO.getPassword()));
        }

        if (updateDTO.getRoleId() != null && !updateDTO.getRoleId().isEmpty()) {
            Role role = roleRepository.findById(updateDTO.getRoleId())
                .orElseThrow(() -> new EntityNotFoundException("Role not found"));
            user.getRoles().clear();
            user.getRoles().add(role);
        }

        if (updateDTO.getActive() != null) {
            user.setActive(updateDTO.getActive());
        }

        return mapper.toUserResponseDTO(userRepository.save(user));
    }

    @Override
    @Transactional
    public void deleteUser(String id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        
        // Validaciones antes de eliminar
        // if (user.getRoles().stream().anyMatch(Role::isSystem)) {
        //     throw new IllegalOperationException("Cannot delete user with system roles");
        // }

        userRepository.delete(user);
    }

    @Override
    @Transactional
    public UserResponseDTO addRoleToUser(String userId, String roleId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "id", roleId));

        // Verificar si el usuario ya tiene el rol
        if (user.getRoles().contains(role)) {
            throw new DuplicateResourceException("User already has this role");
        }

        user.getRoles().add(role);
        User updatedUser = userRepository.save(user);
        return mapper.toUserResponseDTO(updatedUser);
    }

}
