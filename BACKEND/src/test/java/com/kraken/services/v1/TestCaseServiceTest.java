package com.kraken.services.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.responses.v1.TestCaseResponseDTO;
import com.kraken.models.BusinessSector;
import com.kraken.models.KnowledgeBaseRecord;
import com.kraken.models.LibraryApplication;
import com.kraken.models.ServiceCatalog;
import com.kraken.models.TestCase;
import com.kraken.models.TestStandardTransversal;
import com.kraken.models.TestType;
import com.kraken.models.User;
import com.kraken.models.UserProfile;
import com.kraken.repositories.BusinessSectorRepository;
import com.kraken.repositories.KnowledgeBaseRecordRepository;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.repositories.ServiceCatalogRepository;
import com.kraken.repositories.TestCaseRepository;
import com.kraken.repositories.TestCaseRequestRepository;
import com.kraken.repositories.TestStandardTransversalRepository;
import com.kraken.repositories.TestTypeRepository;
import com.kraken.repositories.UserRepository;
import com.kraken.utilities.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TestCaseServiceTest {

    @Mock
    private TestCaseRepository repository;
    @Mock
    private TestTypeRepository testTypeRepository;
    @Mock
    private TestStandardTransversalRepository testStandardTransversalRepository;
    @Mock
    private BusinessSectorRepository businessSectorRepository;
    @Mock
    private ServiceCatalogRepository serviceCatalogRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private SecurityUtils securityUtils;
    @Mock
    private TestCaseRequestRepository testCaseRequestRepository;
    @Mock
    private TestDiscardHistoryService testDiscardHistoryService;
    @Mock
    private LibraryApplicationRepository libraryApplicationRepository;
    @Mock
    private KnowledgeBaseRecordRepository knowledgeBaseRecordRepository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private TestCaseService service;

    private User currentUser;
    private LibraryApplication app;

    @BeforeEach
    void setUp() {
        app = LibraryApplication.builder().id("app-1").name("App QA").organizationId("org-1").build();

        UserProfile profile = new UserProfile();
        profile.setApplication(app);

        currentUser = User.builder()
                .id("user-1")
                .username("qa-user")
                .email("qa@sqasa.co")
                .build();
        currentUser.setProfile(profile);

        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(currentUser);
    }

    @Test
    void approve_createsKnowledgeBaseRecordAsApprovedAndPendingSync() {
        TestType testType = TestType.builder().id(1L).name("Funcional").slug("funcional").build();
        TestStandardTransversal standard = TestStandardTransversal.builder().id(2L).name("ISO 25010").slug("iso-25010").build();
        BusinessSector sector = BusinessSector.builder().id(3L).name("Financiero").slug("financiero").build();
        ServiceCatalog serviceCatalog = ServiceCatalog.builder().id(4L).name("Pagos").slug("pagos").businessSector(sector).build();

        TestCase testCase = TestCase.builder()
                .randomId("tc-123")
                .attributes("{\"title\":\"TC Login\",\"description\":\"Validar login\",\"detail\":\"Paso 1\",\"output_type_format\":\"structured\"}")
                .testType(testType)
                .testStandardTransversal(standard)
                .businessSector(sector)
                .service(serviceCatalog)
                .createdBy(currentUser)
                .libraryApplication(app)
                .isApproved(false)
                .isSynced(true)
                .build();

        when(repository.findById("tc-123")).thenReturn(Optional.of(testCase));
        when(repository.save(any(TestCase.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(knowledgeBaseRecordRepository.findFirstBySourceTestCaseIdAndDeletedAtIsNull("tc-123"))
                .thenReturn(Optional.empty());

        TestCaseResponseDTO response = service.approve("tc-123");

        assertTrue(response.isApproved());
        assertFalse(response.isSynced());

        ArgumentCaptor<KnowledgeBaseRecord> kbCaptor = ArgumentCaptor.forClass(KnowledgeBaseRecord.class);
        verify(knowledgeBaseRecordRepository).save(kbCaptor.capture());
        KnowledgeBaseRecord savedKb = kbCaptor.getValue();

        assertEquals("tc-123", savedKb.getSourceTestCaseId());
        assertEquals("TC Login", savedKb.getTitle());
        assertEquals("Validar login", savedKb.getDescription());
        assertEquals("Paso 1", savedKb.getDetail());
        assertEquals("Financiero", savedKb.getSector());
        assertEquals("Pagos", savedKb.getService());
        assertEquals("ISO 25010", savedKb.getFlow());
        assertEquals("Funcional", savedKb.getTestType());
        assertTrue(savedKb.isApprove());
        assertFalse(savedKb.isSynced());
        assertEquals("user-1", savedKb.getApprovedBy());
    }

    @Test
    void getAllTestCases_returnsOnlyPendingCases() {
        TestCase pending = TestCase.builder()
                .randomId("tc-pending")
                .attributes("{}")
                .createdBy(currentUser)
                .libraryApplication(app)
                .isApproved(false)
                .build();

        when(libraryApplicationRepository.findOrganizationIdByLibraryApplicationId("app-1"))
                .thenReturn(Optional.of("org-1"));
        when(libraryApplicationRepository.findLibraryApplicationIdsByOrganizationId("org-1"))
                .thenReturn(List.of("app-1"));
        when(repository.findByLibraryApplicationIdInAndIsApprovedFalseAndDeletedAtIsNull(List.of("app-1")))
                .thenReturn(List.of(pending));

        List<TestCaseResponseDTO> result = service.getAllTestCases();

        assertEquals(1, result.size());
        assertEquals("tc-pending", result.get(0).id());
        verify(repository).findByLibraryApplicationIdInAndIsApprovedFalseAndDeletedAtIsNull(List.of("app-1"));
    }
}
