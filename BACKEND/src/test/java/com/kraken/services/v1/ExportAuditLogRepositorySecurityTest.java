package com.kraken.services.v1;

import com.kraken.repositories.ExportAuditLogRepository;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class ExportAuditLogRepositorySecurityTest {

    @Test
    void sec04_repositoryDoesNotDeclareDeleteOrRemoveMethods() {
        Method[] methods = ExportAuditLogRepository.class.getMethods();

        assertThat(Arrays.stream(methods)
            .map(Method::getName)
            .filter(name -> name.startsWith("delete") || name.startsWith("remove")))
            .isEmpty();
    }
}