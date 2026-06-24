package com.kraken.services.v1;

import com.kraken.dto.requests.v1.ChangePasswordRequestDTO;
import com.kraken.models.User;
import com.kraken.repositories.UserRepository;
import com.kraken.utilities.SecurityUtils;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PasswordService {
    private final SecurityUtils securityUtils;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void changePassword(ChangePasswordRequestDTO request) {
        // Obtener usuario autenticado
        User user = securityUtils.getCurrentAuthenticatedUser();
        
        // 2. Validar contraseña actual
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new IllegalArgumentException("La contraseña actual es incorrecta");
        }
        
        // 3. Validar que las nuevas contraseñas coincidan
        if (!request.getNewPassword().equals(request.getConfirmNewPassword())) {
            throw new IllegalArgumentException("Las nuevas contraseñas no coinciden");
        }
        
        // 4. Validar que no sea la misma contraseña
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new IllegalArgumentException("La nueva contraseña no puede ser igual a la actual");
        }
        
        // 5. Actualizar contraseña
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));

        user.setAccountVerified(true); // Asegurarse de que la cuenta esté verificada
        userRepository.save(user);
    }
}