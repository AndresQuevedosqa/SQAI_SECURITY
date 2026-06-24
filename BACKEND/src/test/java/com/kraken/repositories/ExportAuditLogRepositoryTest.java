package com.kraken.repositories;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ExportAuditLogRepositoryTest {

    @Test
    void repository_doesNotDeclare_deleteById() {
        assertFalse(hasMethod("deleteById"));
    }

    @Test
    void repository_doesNotDeclare_deleteAll() {
        assertFalse(hasMethod("deleteAll"));
    }

    @Test
    void repository_doesNotDeclare_anyUpdateMethod() {
        Method[] methods = ExportAuditLogRepository.class.getMethods();
        boolean hasUpdateMethod = Arrays.stream(methods)
            .anyMatch(method -> method.getName().toLowerCase().startsWith("update"));

        assertFalse(hasUpdateMethod);
    }

    private boolean hasMethod(String methodName) {
        return Arrays.stream(ExportAuditLogRepository.class.getMethods())
            .anyMatch(method -> method.getName().equals(methodName));
    }
}
