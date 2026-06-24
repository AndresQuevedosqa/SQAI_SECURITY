package com.kraken.services.v1;
import com.kraken.dto.responses.v1.UserMonitoringResponseDTO;
import com.kraken.models.User;
import com.kraken.repositories.UserRepository;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
@Service
public class UserMonitoringService implements UserMonitoringServiceInterface {
    private final UserRepository userRepository;
    public UserMonitoringService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
    @Override
    public UserMonitoringResponseDTO getUserStats() {
        // Contar intentos fallidos
        long totalFailedAttempts = userRepository.sumFailedAttempts();
        // Contar nuevos registros (ejemplo: últimos 7 días)
        long newRegistrations = userRepository.countByCreatedAtAfter(LocalDateTime.now().minusDays(7));
        // Contar bloqueos
        long blockedUsers = userRepository.countByBlockedAtIsNotNull();
        // Calcular tiempo promedio de bloqueo
        List<User> blockedList = userRepository.findByBlockedAtIsNotNull();
        long avgBlockTimeMinutes = (long)blockedList.stream()
                .filter(u -> u.getBlockedUntil() != null)
                .mapToLong(u -> Duration.between(u.getBlockedAt(), u.getBlockedUntil()).toMinutes())
                .average()
                .orElse(0);
        return UserMonitoringResponseDTO.builder()
                .failedAttempts(totalFailedAttempts)
                .newRegistrations(newRegistrations)
                .blockedUsers(blockedUsers)
                .avgBlockTimeMinutes(avgBlockTimeMinutes)
                .build();
    }
}