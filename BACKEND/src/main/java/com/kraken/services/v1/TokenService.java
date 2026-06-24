package com.kraken.services.v1;
import com.kraken.models.UserToken;
import com.kraken.repositories.UserTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.UUID;
@Service
@RequiredArgsConstructor
public class TokenService {

    private final UserTokenRepository tokenRepository;
    public UserToken registerNewToken(String userId, String jti) {
        // Invalida todos los tokens previos del usuario
        tokenRepository.deleteByUserId(userId);

        // Registra el nuevo token
        UserToken token = UserToken.builder()
                .userId(userId)
                .jti(jti)
                .isValid(true)
                .createdAt(LocalDateTime.now())
                .build();
        return tokenRepository.save(token);
    }
    public boolean isTokenValid(String jti) {
        return tokenRepository.findByJtiAndIsValidTrue(jti).isPresent();
    }
    public void invalidateToken(String jti) {
        tokenRepository.findByJtiAndIsValidTrue(jti).ifPresent(token -> {
            token.setValid(false);
            token.setInvalidatedAt(LocalDateTime.now());
            tokenRepository.save(token);
        });
    }
}