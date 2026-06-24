package com.sqai.strategies.service;

import com.sqai.strategies.entity.SuggestedCase;
import com.sqai.strategies.repository.SuggestedCaseRepository;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import java.util.Collections;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SuggestedCaseServiceTest {
    @Mock
    SuggestedCaseRepository repository;
    @InjectMocks
    SuggestedCaseService service;

    public SuggestedCaseServiceTest() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void findAll_returnsList() {
        when(repository.findAll()).thenReturn(Collections.emptyList());
        assertTrue(service.findAll().isEmpty());
    }

    @Test
    void findById_returnsOptional() {
        SuggestedCase entity = new SuggestedCase();
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        assertTrue(service.findById(1L).isPresent());
    }

    @Test
    void save_persistsEntity() {
        SuggestedCase entity = new SuggestedCase();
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
