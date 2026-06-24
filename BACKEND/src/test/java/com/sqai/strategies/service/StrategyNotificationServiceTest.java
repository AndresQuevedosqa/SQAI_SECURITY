package com.sqai.strategies.service;

import com.kraken.dto.requests.v1.NotificationRequestDTO;
import com.kraken.models.User;
import com.kraken.repositories.UserRepository;
import com.kraken.services.v1.NotificationServiceInterface;
import com.sqai.strategies.entity.Strategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.web.client.RestTemplate;

import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StrategyNotificationServiceTest {

    private NotificationServiceInterface notificationService;
    private UserRepository userRepository;
    private RestTemplate webhookClient;
    private Environment environment;
    private StrategyNotificationService service;

    @BeforeEach
    void setUp() {
        notificationService = mock(NotificationServiceInterface.class);
        userRepository = mock(UserRepository.class);
        webhookClient = mock(RestTemplate.class);
        environment = mock(Environment.class);
        service = new StrategyNotificationService(notificationService, userRepository, webhookClient, environment);
    }

    @Test
    void notifyCreatorInApp_sendsOnlyInAppNotification() {
        Strategy strategy = sampleStrategy();
        User creator = user("creator-id", "analyst@sqai.co", "Analyst QA");
        when(userRepository.findByEmailAndDeletedAtIsNull("analyst@sqai.co"))
            .thenReturn(Optional.of(creator));

        service.notifyCreatorInApp(strategy, "Recordatorio", "Mensaje de recordatorio");

        verify(notificationService, times(1)).create(any(NotificationRequestDTO.class));
        verify(webhookClient, never()).postForEntity(any(String.class), any(), eq(Void.class));
    }

    @Test
    void notifyCreatorInApp_skipsWhenCreatorNotFound() {
        Strategy strategy = sampleStrategy();
        when(userRepository.findByEmailAndDeletedAtIsNull("analyst@sqai.co"))
            .thenReturn(Optional.empty());

        service.notifyCreatorInApp(strategy, "Recordatorio", "Mensaje de recordatorio");

        verify(notificationService, never()).create(any(NotificationRequestDTO.class));
        verify(webhookClient, never()).postForEntity(any(String.class), any(), eq(Void.class));
    }

    private Strategy sampleStrategy() {
        Strategy strategy = new Strategy();
        strategy.setId(99L);
        strategy.setOrgId("org-123");
        strategy.setCreatedBy("analyst@sqai.co");
        strategy.setInputText("Estrategia de pruebas para módulo de login y sesiones");
        strategy.setStatus("GENERATED");
        return strategy;
    }

    private User user(String id, String email, String displayName) {
        User user = User.builder()
            .id(id)
            .email(email)
            .username(displayName.toLowerCase().replace(' ', '.'))
            .roles(Set.of())
            .organizations(Set.of())
            .build();
        return user;
    }
}
