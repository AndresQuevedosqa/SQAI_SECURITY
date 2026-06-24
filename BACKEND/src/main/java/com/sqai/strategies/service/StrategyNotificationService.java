package com.sqai.strategies.service;

import com.kraken.dto.requests.v1.NotificationRequestDTO;
import com.kraken.models.Notification;
import com.kraken.models.User;
import com.kraken.repositories.UserRepository;
import com.kraken.services.v1.NotificationServiceInterface;
import com.sqai.strategies.entity.Strategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
public class StrategyNotificationService {

    private final NotificationServiceInterface notificationService;
    private final UserRepository userRepository;
    private final RestTemplate webhookClient;
    private final Environment environment;

    public StrategyNotificationService(NotificationServiceInterface notificationService,
                                       UserRepository userRepository,
                                       @Qualifier("validationHttpClient") RestTemplate webhookClient,
                                       Environment environment) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.webhookClient = webhookClient;
        this.environment = environment;
    }

    public void notifyCreatorInApp(Strategy strategy, String title, String message) {
        Optional<User> creator = findCreator(strategy);
        creator.ifPresent(user -> createInAppNotification(user.getId(), title, message, Notification.NotificationType.SYSTEM));
    }

    private void createInAppNotification(String userId,
                                         String title,
                                         String message,
                                         Notification.NotificationType type) {
        NotificationRequestDTO request = new NotificationRequestDTO();
        request.setUserId(userId);
        request.setTitle(title);
        request.setMessage(message);
        request.setNotificationType(type);
        notificationService.create(request);
    }

    private void sendWebhook(Strategy strategy, String eventType) {
        String url = resolveWebhookUrl(strategy.getOrgId());
        if (!StringUtils.hasText(url)) {
            return;
        }

        Map<String, Object> payload = buildWebhookPayload(strategy, eventType);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        try {
            webhookClient.postForEntity(url, new HttpEntity<>(payload, headers), Void.class);
        } catch (Exception ex) {
            log.error("Error invoking strategy webhook for event {} and strategy {}: {}",
                eventType, strategy.getId(), ex.getMessage(), ex);
        }
    }

    private Map<String, Object> buildWebhookPayload(Strategy strategy, String eventType) {
        Optional<User> creator = findCreator(strategy);
        Map<String, Object> createdBy = new LinkedHashMap<>();
        createdBy.put("id", creator.map(User::getId).orElse(null));
        createdBy.put("name", creator.map(User::getDisplayName).orElse(strategy.getCreatedBy()));
        createdBy.put("email", strategy.getCreatedBy());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event_type", eventType);
        payload.put("strategy_id", String.valueOf(strategy.getId()));
        payload.put("strategy_title", strategyTitle(strategy));
        payload.put("created_by", createdBy);
        payload.put("org_id", strategy.getOrgId());
        payload.put("timestamp", Instant.now().toString());
        return payload;
    }

    private Optional<User> findCreator(Strategy strategy) {
        if (!StringUtils.hasText(strategy.getCreatedBy())) {
            return Optional.empty();
        }
        return userRepository.findByEmailAndDeletedAtIsNull(strategy.getCreatedBy());
    }

    private String resolveWebhookUrl(String orgId) {
        String orgSpecific = environment.getProperty("strategy.notifications.webhook-org." + orgId);
        if (StringUtils.hasText(orgSpecific)) {
            return orgSpecific;
        }
        return environment.getProperty("strategy.notifications.webhook-url", "");
    }

    private String strategyTitle(Strategy strategy) {
        String source = StringUtils.hasText(strategy.getInputText()) ? strategy.getInputText().trim() : null;
        if (!StringUtils.hasText(source)) {
            return strategyLabel(strategy);
        }
        String singleLine = source.replaceAll("\\s+", " ").trim();
        return singleLine.length() <= 80 ? singleLine : singleLine.substring(0, 80) + "...";
    }

    private String strategyLabel(Strategy strategy) {
        return "#" + strategy.getId();
    }
}
