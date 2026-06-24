package com.kraken.services.v1;

import com.kraken.dto.responses.v1.BusinessSectorResponseDTO;
import com.kraken.models.BusinessSector;
import com.kraken.models.ServiceCatalog;
import com.kraken.repositories.BusinessSectorRepository;
import com.kraken.repositories.ServiceCatalogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BusinessSectorServiceTest {

    @Mock
    private BusinessSectorRepository repository;

    @Mock
    private ServiceCatalogRepository serviceCatalogRepository;

    @InjectMocks
    private BusinessSectorService service;

    @Test
    void getAll_withoutServiceFilter_returnsSectorsWithAssociatedServices() {
        BusinessSector financiero = BusinessSector.builder().id(1L).slug("fin").name("Financiero").isActive(true).build();
        BusinessSector seguridad = BusinessSector.builder().id(2L).slug("seg").name("Seguridad").isActive(true).build();

        ServiceCatalog login = ServiceCatalog.builder().id(10L).slug("login").name("Login").businessSector(financiero).isActive(true).build();
        ServiceCatalog transfer = ServiceCatalog.builder().id(11L).slug("transfer").name("Transferencias").businessSector(financiero).isActive(true).build();
        ServiceCatalog auth = ServiceCatalog.builder().id(12L).slug("auth").name("Autenticacion").businessSector(seguridad).isActive(true).build();

        when(repository.findAll()).thenReturn(List.of(financiero, seguridad));
        when(serviceCatalogRepository.findAllByBusinessSectorIdIn(anyList())).thenReturn(List.of(login, transfer, auth));

        List<BusinessSectorResponseDTO> result = service.getAll(null);

        assertEquals(2, result.size());
        assertEquals(2, result.get(0).services().size());
        assertEquals(1, result.get(1).services().size());
        verify(repository).findAll();
    }

    @Test
    void getAll_withServiceFilter_returnsOnlyAssociatedSector() {
        BusinessSector financiero = BusinessSector.builder().id(1L).slug("fin").name("Financiero").isActive(true).build();
        ServiceCatalog login = ServiceCatalog.builder().id(10L).slug("login").name("Login").businessSector(financiero).isActive(true).build();

        when(repository.findAllByServiceId(10L)).thenReturn(List.of(financiero));
        when(serviceCatalogRepository.findAllByBusinessSectorIdIn(List.of(1L))).thenReturn(List.of(login));

        List<BusinessSectorResponseDTO> result = service.getAll(10L);

        assertEquals(1, result.size());
        assertEquals("Financiero", result.get(0).name());
        assertEquals(1, result.get(0).services().size());
        assertEquals("Login", result.get(0).services().get(0).name());
        verify(repository).findAllByServiceId(10L);
    }
}
