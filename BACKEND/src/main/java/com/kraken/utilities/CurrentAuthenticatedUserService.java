package com.kraken.utilities;

import com.kraken.models.User;
import com.kraken.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CurrentAuthenticatedUserService {

    private final UserRepository userRepository;

    @Cacheable(cacheNames = "userSecurityContext", key = "#email + ':' + #tokenVersion", sync = true)
    @Transactional(readOnly = true)
    public User loadUser(String email, Integer tokenVersion) {
        User user = userRepository.findByEmailWithSecurityContext(email)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + email));

        if (tokenVersion != null && user.getTokenVersion() != tokenVersion) {
            throw new UsernameNotFoundException("TokenVersion inválido para usuario: " + email);
        }

        return user;
    }
}