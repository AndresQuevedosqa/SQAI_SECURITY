package com.sqai.strategies.service;

import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import java.util.Collections;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RiskAuditLogServiceTest {
    @Mock
    RiskAuditLogRepository repository;
    @InjectMocks
    RiskAuditLogService service;

    public RiskAuditLogServiceTest() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void findAll_returnsList() {
        when(repository.findAll()).thenReturn(Collections.emptyList());
        assertTrue(service.findAll().isEmpty());
    }

    @Test
    void findById_returnsOptional() {
        RiskAuditLog entity = new RiskAuditLog();
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        assertTrue(service.findById(1L).isPresent());
    }

    @Test
    void save_persistsEntity() {
        RiskAuditLog entity = new RiskAuditLog();
        when(repository.save(entity)).thenReturn(entity);
        assertEquals(entity, service.save(entity));
    }

    @Test
    void deleteById_deletesEntity() {
        doNothing().when(repository).deleteById(1L);
        service.deleteById(1L);
        verify(repository, times(1)).deleteById(1L);
    }
}
