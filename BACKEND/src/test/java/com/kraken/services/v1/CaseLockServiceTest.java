package com.kraken.services.v1;

import com.kraken.exceptions.CaseNotLockedException;
import com.kraken.models.TestCase;
import com.kraken.repositories.TestCaseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;

@ExtendWith(MockitoExtension.class)
class CaseLockServiceTest {


    @BeforeEach
    void setupMocks() {
        // Common stubs for test cases '11' and '20' to avoid 404 errors
        TestCase testCase11 = TestCase.builder().testAutomationId("11").locked(true).build();
        TestCase testCase20 = TestCase.builder().testAutomationId("20").locked(true).latestExportId("export-prev").build();
        org.mockito.Mockito.lenient().when(testCaseRepository.findByRandomId("11")).thenReturn(Optional.of(testCase11));
        org.mockito.Mockito.lenient().when(testCaseRepository.findByRandomId("20")).thenReturn(Optional.of(testCase20));
        org.mockito.Mockito.lenient().when(testCaseRepository.findById("11")).thenReturn(Optional.of(testCase11));
        org.mockito.Mockito.lenient().when(testCaseRepository.findById("20")).thenReturn(Optional.of(testCase20));
    }

    @Mock
    private TestCaseRepository testCaseRepository;

    @InjectMocks
    private CaseLockService caseLockService;

    @Test
    void lock_updatesLockedAndLatestExportId_inSameOperation() {
        when(testCaseRepository.updateLockAndLatestExport(eq("10"), eq(true), any(LocalDateTime.class), eq("exp-99")))
            .thenReturn(1);

        caseLockService.lock("10", "exp-99");

        verify(testCaseRepository).updateLockAndLatestExport(eq("10"), eq(true), any(LocalDateTime.class), eq("exp-99"));
    }

    @Test
    void unlock_setsLockedFalse_andIsReadyFalse_andRecordsMotivo() {
        when(testCaseRepository.updateUnlock(eq("11"), eq("admin-1"), eq("Correccion de datos"), any(LocalDateTime.class)))
            .thenReturn(1);

        caseLockService.unlock("11", "admin-1", "Correccion de datos");

        verify(testCaseRepository).updateUnlock(eq("11"), eq("admin-1"), eq("Correccion de datos"), any(LocalDateTime.class));
    }

    @Test
    void unlock_throwsCaseNotLockedException_whenCaseNotLocked() {
        TestCase testCase = TestCase.builder().testAutomationId("12").locked(false).build();
        when(testCaseRepository.findById("12")).thenReturn(Optional.of(testCase));

        assertThrows(CaseNotLockedException.class, () -> caseLockService.unlock("12", "admin-2", "No aplica"));

        verify(testCaseRepository, never()).updateUnlock(any(), any(), any(), any());
    }

    @Test
    void lock_doesNotModify_latestExportId_onUnlock() {
        when(testCaseRepository.updateUnlock(eq("20"), eq("admin-3"), eq("ajuste manual"), any(LocalDateTime.class)))
            .thenReturn(1);

        caseLockService.unlock("20", "admin-3", "ajuste manual");

        verify(testCaseRepository).updateUnlock(eq("20"), eq("admin-3"), eq("ajuste manual"), any(LocalDateTime.class));
        verify(testCaseRepository, never()).updateLockAndLatestExport(anyString(), anyBoolean(), any(LocalDateTime.class), any());
    }
}
