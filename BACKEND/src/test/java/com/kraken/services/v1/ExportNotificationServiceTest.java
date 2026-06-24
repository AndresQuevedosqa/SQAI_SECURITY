package com.kraken.services.v1;

import com.kraken.dto.requests.v1.NotificationRequestDTO;
import com.kraken.models.IntegrationConnection;
import com.kraken.models.User;
import com.kraken.repositories.IntegrationConnectionRepository;
import com.kraken.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExportNotificationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private IntegrationConnectionRepository integrationConnectionRepository;

    @Mock
    private NotificationServiceInterface notificationService;

    @InjectMocks
    private ExportNotificationService exportNotificationService;

    @Test
    void notifyAdmin_invokesCreateOncePerAdmin() {
        IntegrationConnection connection = IntegrationConnection.builder()
            .id("conn-1")
            .organizationId("org-1")
            .provider("jira")
            .environment("qa")
            .build();

        User admin1 = User.builder().id("00000000-0000-0000-0000-000000000001").username("admin1").email("a1@test.com").password("x").build();
        User admin2 = User.builder().id("00000000-0000-0000-0000-000000000002").username("admin2").email("a2@test.com").password("x").build();

        when(integrationConnectionRepository.findByIdAndOrganizationId("conn-1", "org-1")).thenReturn(Optional.of(connection));
        when(userRepository.findActiveByOrganizationIdAndRoleNames(any(), any())).thenReturn(List.of(admin1, admin2));

        exportNotificationService.notifyAdmin("org-1", "conn-1");

        verify(notificationService, times(2)).create(any(NotificationRequestDTO.class));
    }

    @Test
    void notifyAdmin_doesNotPropagateCreateException() {
        IntegrationConnection connection = IntegrationConnection.builder()
            .id("conn-2")
            .organizationId("org-1")
            .provider("azure_devops")
            .environment("prod")
            .build();
        User admin = User.builder().id("00000000-0000-0000-0000-000000000003").username("admin3").email("a3@test.com").password("x").build();

        when(integrationConnectionRepository.findByIdAndOrganizationId("conn-2", "org-1")).thenReturn(Optional.of(connection));
        when(userRepository.findActiveByOrganizationIdAndRoleNames(any(), any())).thenReturn(List.of(admin));
        when(notificationService.create(any(NotificationRequestDTO.class))).thenThrow(new RuntimeException("fail"));

        assertDoesNotThrow(() -> exportNotificationService.notifyAdmin("org-1", "conn-2"));
        verify(notificationService, times(1)).create(any(NotificationRequestDTO.class));
    }

    @Test
    void notifyAdmin_buildsExpectedActionUrlInMessage() {
        IntegrationConnection connection = IntegrationConnection.builder()
            .id("conn-3")
            .organizationId("org-1")
            .provider("jira")
            .environment("dev")
            .build();
        User admin = User.builder().id("00000000-0000-0000-0000-000000000004").username("admin4").email("a4@test.com").password("x").build();

        when(integrationConnectionRepository.findByIdAndOrganizationId("conn-3", "org-1")).thenReturn(Optional.of(connection));
        when(userRepository.findActiveByOrganizationIdAndRoleNames(any(), any())).thenReturn(List.of(admin));

        exportNotificationService.notifyAdmin("org-1", "conn-3");

        ArgumentCaptor<NotificationRequestDTO> captor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
        verify(notificationService).create(captor.capture());
        assertEquals("00000000-0000-0000-0000-000000000004", captor.getValue().getUserId());
        org.junit.jupiter.api.Assertions.assertTrue(captor.getValue().getMessage().contains("/configuracion/integraciones/conn-3"));
    }
}
