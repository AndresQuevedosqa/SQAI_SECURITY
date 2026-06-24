package com.kraken.services.v1;

import com.kraken.dto.requests.v1.NotificationRequestDTO;
import com.kraken.models.IntegrationConnection;
import com.kraken.models.Notification;
import com.kraken.models.User;
import com.kraken.repositories.IntegrationConnectionRepository;
import com.kraken.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class ExportNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(ExportNotificationService.class);
    private static final Set<String> ADMIN_ROLE_NAMES = Set.of("ADMIN", "ADMINISTRATOR", "ROLE_ADMIN");

    private final UserRepository userRepository;
    private final IntegrationConnectionRepository integrationConnectionRepository;
    private final NotificationServiceInterface notificationService;

    @Transactional
    public void notifyAdmin(String orgId, String connectionId) {
        try {
            IntegrationConnection connection = integrationConnectionRepository
                .findByIdAndOrganizationId(connectionId, orgId)
                .orElse(null);

            if (connection == null) {
                logger.warn("Cannot notify admins: connection {} not found in org {}", connectionId, orgId);
                return;
            }

            String providerLabel = "jira".equalsIgnoreCase(connection.getProvider()) ? "Jira" : "Azure DevOps";
            String message = String.format(
                "El API Token de la conexion %s (%s) ha expirado o es invalido. Accion: /configuracion/integraciones/%s",
                providerLabel,
                connection.getEnvironment(),
                connectionId
            );

            for (User admin : userRepository.findActiveByOrganizationIdAndRoleNames(orgId, ADMIN_ROLE_NAMES)) {
                try {
                    NotificationRequestDTO request = new NotificationRequestDTO();
                    request.setUserId(admin.getId());
                    request.setTitle("Error de autenticacion en integracion externa");
                    request.setMessage(message);
                    request.setNotificationType(Notification.NotificationType.ALERT);
                    notificationService.create(request);
                } catch (Exception ex) {
                    logger.error("Failed to notify admin {} for connection {}", admin.getId(), connectionId, ex);
                }
            }
        } catch (Exception ex) {
            logger.error("notifyAdmin failed for org {} and connection {}", orgId, connectionId, ex);
        }
    }
}
