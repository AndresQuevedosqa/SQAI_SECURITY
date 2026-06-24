package com.kraken.jobs;

import com.kraken.models.LibraryApplication;
import com.kraken.models.Organization;
import com.kraken.models.TestCase;
import com.kraken.models.TestCaseDiscardHistory;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.repositories.TestCaseDiscardHistoryRepository;
import com.kraken.repositories.TestCaseRepository;
import com.kraken.services.v1.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TestCaseExpirationJobTest {

    @Mock
    private TestCaseRepository testCaseRepository;

    @Mock
    private TestCaseDiscardHistoryRepository historyRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private TestCaseExpirationJob job;

    private static final String USER_ID        = "user-uuid-001";
    private static final String ORG_ID         = "org-uuid-001";
    private static final String LIB_APP_ORG_ID = "org-uuid-lib-app";

    // ─── helpers ──────────────────────────────────────────────────────────────

    private Organization mockOrg(String id) {
        Organization org = mock(Organization.class);
        when(org.getId()).thenReturn(id);
        return org;
    }

    private User buildUserWithDefaultOrg(String userId, Organization defaultOrg) {
        User user = User.builder()
                .id(userId).username("tester").email("t@test.com").password("x")
                .build();
        UserOrganization uo = UserOrganization.builder()
                .user(user).organization(defaultOrg).isDefault(true)
                .build();
        Set<UserOrganization> orgs = new HashSet<>();
        orgs.add(uo);
        user.setOrganizations(orgs);
        return user;
    }

    private User buildUserWithoutDefaultOrg(String userId) {
        User user = User.builder()
                .id(userId).username("tester").email("t@test.com").password("x")
                .build();
        user.setOrganizations(new HashSet<>());
        return user;
    }

    private LibraryApplication buildLibraryApp(String orgId) {
        return LibraryApplication.builder()
                .id("lib-app-001").name("App Test").organizationId(orgId)
                .build();
    }

    private TestCase buildTestCase(Long id, User createdBy, LibraryApplication libraryApp) {
        TestCase tc = new TestCase();
        tc.setTestAutomationId(String.valueOf(id));
        tc.setCreatedBy(createdBy);
        tc.setLibraryApplication(libraryApp);
        tc.setCreatedAt(LocalDateTime.now().minusDays(8));
        return tc;
    }

    // ─── expireOldTestCases() ─────────────────────────────────────────────────

    @Test
    void expireOldTestCases_usaQueryConValidationStatusRecommended() {
        when(testCaseRepository
                .findByValidationStatusAndCreatedAtBeforeAndIsApprovedFalseAndDeletedAtIsNull(
                        eq("RECOMMENDED"), any(LocalDateTime.class)))
                .thenReturn(List.of());

        job.expireOldTestCases();

        verify(testCaseRepository)
                .findByValidationStatusAndCreatedAtBeforeAndIsApprovedFalseAndDeletedAtIsNull(
                        eq("RECOMMENDED"), any(LocalDateTime.class));
        verify(testCaseRepository, never())
                .findByCreatedAtBeforeAndIsApprovedFalse(any());
    }

    @Test
    void expireOldTestCases_sinCasosExpirados_noInteractuaConHistorialNiNotificaciones() {
        when(testCaseRepository
                .findByValidationStatusAndCreatedAtBeforeAndIsApprovedFalseAndDeletedAtIsNull(any(), any()))
                .thenReturn(List.of());

        job.expireOldTestCases();

        verifyNoInteractions(historyRepository, notificationService);
        verify(testCaseRepository, never()).delete(any(TestCase.class));
    }

    @Test
    void expireOldTestCases_conUnCasoExpirado_procesaCompletamente() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(42L, user, buildLibraryApp(LIB_APP_ORG_ID));

        when(testCaseRepository
                .findByValidationStatusAndCreatedAtBeforeAndIsApprovedFalseAndDeletedAtIsNull(any(), any()))
                .thenReturn(List.of(tc));

        job.expireOldTestCases();

        verify(historyRepository, times(1)).save(any(TestCaseDiscardHistory.class));
        verify(notificationService, times(1)).createExpirationNotification(eq(USER_ID), eq("42"));
        verify(testCaseRepository, times(1)).delete(any(TestCase.class));
    }

    @Test
    void expireOldTestCases_conDosCasosExpirados_procesaAmbos() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc1 = buildTestCase(1L, user, buildLibraryApp(LIB_APP_ORG_ID));
        TestCase tc2 = buildTestCase(2L, user, buildLibraryApp(LIB_APP_ORG_ID));

        when(testCaseRepository
                .findByValidationStatusAndCreatedAtBeforeAndIsApprovedFalseAndDeletedAtIsNull(any(), any()))
                .thenReturn(List.of(tc1, tc2));

        job.expireOldTestCases();

        verify(historyRepository, times(2)).save(any(TestCaseDiscardHistory.class));
        verify(notificationService, times(2)).createExpirationNotification(any(), any());
        verify(testCaseRepository, times(2)).delete(any(TestCase.class));
    }

    // ─── procesarCasoExpirado() — campos del historial ───────────────────────

    @Test
    void procesarCasoExpirado_setCaseTypeRecomendado() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(1L, user, buildLibraryApp(LIB_APP_ORG_ID));

        job.procesarCasoExpirado(tc);

        ArgumentCaptor<TestCaseDiscardHistory> captor = ArgumentCaptor.forClass(TestCaseDiscardHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getCaseType()).isEqualTo("RECOMENDADO");
    }

    @Test
    void procesarCasoExpirado_setDiscardedByYCreatedByConIdDelUsuarioCreador() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(1L, user, buildLibraryApp(LIB_APP_ORG_ID));

        job.procesarCasoExpirado(tc);

        ArgumentCaptor<TestCaseDiscardHistory> captor = ArgumentCaptor.forClass(TestCaseDiscardHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getDiscardedBy()).isEqualTo(USER_ID);
        assertThat(captor.getValue().getCreatedBy()).isEqualTo(USER_ID);
    }

    @Test
    void procesarCasoExpirado_setStatusDISCARDED() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(1L, user, buildLibraryApp(LIB_APP_ORG_ID));

        job.procesarCasoExpirado(tc);

        ArgumentCaptor<TestCaseDiscardHistory> captor = ArgumentCaptor.forClass(TestCaseDiscardHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("DISCARDED");
    }

    @Test
    void procesarCasoExpirado_setTestCaseIdCorrecto() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(99L, user, buildLibraryApp(LIB_APP_ORG_ID));

        job.procesarCasoExpirado(tc);

        ArgumentCaptor<TestCaseDiscardHistory> captor = ArgumentCaptor.forClass(TestCaseDiscardHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getTestAutomationId()).isEqualTo("99");
    }

    // ─── procesarCasoExpirado() — cascada de organizationId ──────────────────

    @Test
    void procesarCasoExpirado_conOrgDefault_usaOrgDefaultDelUsuario() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(1L, user, buildLibraryApp(LIB_APP_ORG_ID));

        job.procesarCasoExpirado(tc);

        ArgumentCaptor<TestCaseDiscardHistory> captor = ArgumentCaptor.forClass(TestCaseDiscardHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getOrganizationId()).isEqualTo(ORG_ID);
    }

    @Test
    void procesarCasoExpirado_sinOrgDefault_usaOrgDeLibraryApplication() {
        User user = buildUserWithoutDefaultOrg(USER_ID);
        TestCase tc = buildTestCase(2L, user, buildLibraryApp(LIB_APP_ORG_ID));

        job.procesarCasoExpirado(tc);

        ArgumentCaptor<TestCaseDiscardHistory> captor = ArgumentCaptor.forClass(TestCaseDiscardHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getOrganizationId()).isEqualTo(LIB_APP_ORG_ID);
    }

    @Test
    void procesarCasoExpirado_sinOrgDefaultNiLibraryApp_usaPrimeraOrgActivaDelUsuario() {
        String fallbackOrgId = "org-fallback-001";
        Organization fallbackOrg = mockOrg(fallbackOrgId);

        User user = buildUserWithoutDefaultOrg(USER_ID);
        UserOrganization uo = UserOrganization.builder()
                .user(user).organization(fallbackOrg).isDefault(false)
                .build();
        user.setOrganizations(Set.of(uo));

        LibraryApplication libAppSinOrg = LibraryApplication.builder()
                .id("app-sin-org").name("Sin Org").organizationId(null).build();
        TestCase tc = buildTestCase(3L, user, libAppSinOrg);

        job.procesarCasoExpirado(tc);

        ArgumentCaptor<TestCaseDiscardHistory> captor = ArgumentCaptor.forClass(TestCaseDiscardHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getOrganizationId()).isEqualTo(fallbackOrgId);
    }

    @Test
    void procesarCasoExpirado_orgActivaConDeletedAtNulo_esIncluida() {
        String activeOrgId = "org-active-001";
        Organization activeOrg = mockOrg(activeOrgId);

        User user = buildUserWithoutDefaultOrg(USER_ID);
        UserOrganization uoActiva = UserOrganization.builder()
                .user(user).organization(activeOrg).isDefault(false)
                .build();
        uoActiva.setDeletedAt(null);
        user.setOrganizations(Set.of(uoActiva));

        TestCase tc = buildTestCase(4L, user,
                LibraryApplication.builder().id("app").name("app").organizationId(null).build());

        job.procesarCasoExpirado(tc);

        ArgumentCaptor<TestCaseDiscardHistory> captor = ArgumentCaptor.forClass(TestCaseDiscardHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getOrganizationId()).isEqualTo(activeOrgId);
    }

    @Test
    void procesarCasoExpirado_orgConDeletedAtNoNulo_esExcluida() {
        // No se llama getId() porque el filtro la excluye antes — no usar mockOrg()
        Organization deletedOrg = mock(Organization.class);

        User user = buildUserWithoutDefaultOrg(USER_ID);
        UserOrganization uoBorrada = UserOrganization.builder()
                .user(user).organization(deletedOrg).isDefault(false)
                .build();
        uoBorrada.setDeletedAt(LocalDateTime.now().minusDays(1));
        user.setOrganizations(Set.of(uoBorrada));

        TestCase tc = buildTestCase(5L, user,
                LibraryApplication.builder().id("app").name("app").organizationId(null).build());

        job.procesarCasoExpirado(tc);

        // Sin org resoluble → historial guardado sin organizationId
        ArgumentCaptor<TestCaseDiscardHistory> captor = ArgumentCaptor.forClass(TestCaseDiscardHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getOrganizationId()).isNull();
    }

    // ─── procesarCasoExpirado() — notificación y eliminación ─────────────────

    @Test
    void procesarCasoExpirado_enviaNotificacionAlUsuarioCreador() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(5L, user, buildLibraryApp(LIB_APP_ORG_ID));

        job.procesarCasoExpirado(tc);

        verify(notificationService).createExpirationNotification(eq(USER_ID), eq("5"));
    }

    @Test
    void procesarCasoExpirado_eliminaElCasoDespuesDeNotificar() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(6L, user, buildLibraryApp(LIB_APP_ORG_ID));

        job.procesarCasoExpirado(tc);

        var orden = inOrder(notificationService, testCaseRepository);
        orden.verify(notificationService).createExpirationNotification(any(), any());
        orden.verify(testCaseRepository).delete(any(TestCase.class));
    }

    // ─── procesarCasoExpirado() — manejo de errores ──────────────────────────

    @Test
    void procesarCasoExpirado_errorEnHistorial_noPropagaExcepcion() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(7L, user, buildLibraryApp(LIB_APP_ORG_ID));
        when(historyRepository.save(any())).thenThrow(new RuntimeException("DB error simulado"));

        assertDoesNotThrow(() -> job.procesarCasoExpirado(tc));
    }

    @Test
    void procesarCasoExpirado_errorEnHistorial_noEnviaNotificacionNiEliminaCaso() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(8L, user, buildLibraryApp(LIB_APP_ORG_ID));
        when(historyRepository.save(any())).thenThrow(new RuntimeException("DB error simulado"));

        job.procesarCasoExpirado(tc);

        verify(notificationService, never()).createExpirationNotification(any(), any());
        verify(testCaseRepository, never()).delete(any(TestCase.class));
    }

    @Test
    void procesarCasoExpirado_errorEnNotificacion_noPropagaExcepcionNiEliminaCaso() {
        Organization org = mockOrg(ORG_ID);
        User user = buildUserWithDefaultOrg(USER_ID, org);
        TestCase tc = buildTestCase(9L, user, buildLibraryApp(LIB_APP_ORG_ID));
        doThrow(new RuntimeException("notificacion fallida"))
                .when(notificationService).createExpirationNotification(any(), any());

        // El catch cubre todo el bloque; el caso tampoco se elimina cuando la notificación falla
        assertDoesNotThrow(() -> job.procesarCasoExpirado(tc));
        verify(testCaseRepository, never()).delete(any(TestCase.class));
    }
}
