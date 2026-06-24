package com.sqai.krakenassistant.controller;

import com.kraken.annotations.RequirePermission;
import com.kraken.annotations.SuppressBodyLog;
import com.kraken.enums.Permission;
import com.sqai.krakenassistant.dto.CreateJobRequest;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TE-15 — Verifica mediante reflexión que:
 *   a) POST /jobs tiene @SuppressBodyLog (body sensible no aparece en access logs)
 *   b) Ambos endpoints tienen @RequirePermission(KRAKEN_ASSISTANT_USE)
 *
 * No requiere contexto Spring — es una afirmación sobre la estructura del código.
 */
class KrakenAssistantAnnotationsTest {

    @Test
    void te15a_postJobs_tieneAnnotationSuppressBodyLog() throws Exception {
        Method createJob = KrakenAssistantController.class
                .getMethod("createJob", CreateJobRequest.class);

        assertThat(createJob.isAnnotationPresent(SuppressBodyLog.class))
                .as("POST /jobs debe tener @SuppressBodyLog para evitar que el body aparezca en logs")
                .isTrue();

        System.out.println("[TE-15a] @SuppressBodyLog presente en createJob ✓");
    }

    @Test
    void te15b_postJobs_tieneRequirePermissionKrakenAssistantUse() throws Exception {
        Method createJob = KrakenAssistantController.class
                .getMethod("createJob", CreateJobRequest.class);

        RequirePermission perm = createJob.getAnnotation(RequirePermission.class);
        assertThat(perm).isNotNull();
        assertThat(perm.value()).contains(Permission.KRAKEN_ASSISTANT_USE);

        System.out.println("[TE-15b] @RequirePermission(KRAKEN_ASSISTANT_USE) en createJob ✓");
    }

    @Test
    void te15c_getJobStatus_tieneRequirePermissionKrakenAssistantUse() throws Exception {
        Method getStatus = KrakenAssistantController.class
                .getMethod("getJobStatus", String.class);

        RequirePermission perm = getStatus.getAnnotation(RequirePermission.class);
        assertThat(perm).isNotNull();
        assertThat(perm.value()).contains(Permission.KRAKEN_ASSISTANT_USE);

        System.out.println("[TE-15c] @RequirePermission(KRAKEN_ASSISTANT_USE) en getJobStatus ✓");
    }
}
