package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestCaseDiscardRequestDTO;
import com.kraken.dto.responses.v1.TestCaseDiscardResponseDTO;
import com.kraken.models.TestCaseDiscardHistory;
import com.kraken.models.User;
import com.kraken.repositories.TestCaseDiscardHistoryRepository;
import com.kraken.utilities.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class TestDiscardHistoryService implements TestDiscardHistoryServiceInterface {

    @Autowired
    private TestCaseDiscardHistoryRepository repository;
    
    @Autowired
    private SecurityUtils securityUtils;


    @Override
    public void registrarDescarte(String testCaseId, String user, String motivo, String orgId) {
        TestCaseDiscardHistory history = new TestCaseDiscardHistory();
        history.setTestAutomationId(testCaseId);
        history.setDiscardedBy(user);
        history.setReason(motivo);
        history.setOrganizationId(orgId);
        history.setStatus("DISCARDED");
        history.setDiscardedAt(LocalDateTime.now());
        repository.save(history);
    }

    @Override
    public void saveLeaderAction(String testCaseId, String leader, String action, String comments, String orgId) {
        TestCaseDiscardHistory history = new TestCaseDiscardHistory();
        history.setTestAutomationId(testCaseId);
        history.setCaseType("RECOMMENDED");
        history.setLeaderAction(action);
        history.setLeaderComments(comments);
        history.setReviewedBy(leader);
        history.setReviewedAt(LocalDateTime.now());
        history.setOrganizationId(orgId);
        history.setStatus(action.equalsIgnoreCase("DISCARDED") ? "DISCARDED" : "APPROVED");
        repository.save(history);
    }

    @Override
    public List<TestCaseDiscardHistory> obtenerHistorial (String orgId){
        return repository.findByOrganizationId(orgId);
    }

    @Override
    public List<TestCaseDiscardHistory> obtenerHistoriaVisible() {
        LocalDateTime limite = LocalDateTime.now().minusDays(7);
        return repository.findVisible(limite);
    }

    @Override
    public List<TestCaseDiscardHistory> getNextToExpire(){
        LocalDateTime limit = LocalDateTime.now().plusDays(5);
        return repository.findByExpirationDateBefore(limit);
    }

    /**
     * Crear un nuevo registro de descarte de caso de prueba.
     * El usuario que descartó será el usuario autenticado actualmente en el sistema.
     * @param requestDTO Datos del descarte a registrar
     * @return DTO con la información del registro creado
     */
    @Override
    public TestCaseDiscardResponseDTO createDiscardHistory(TestCaseDiscardRequestDTO requestDTO) {
        // Obtener el usuario autenticado actualmente en el sistema
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        
        TestCaseDiscardHistory history = TestCaseDiscardHistory.builder()
            .testAutomationId(requestDTO.getTestCaseId())
            .discardedBy(currentUser.getId().toString())
            .discardedAt(requestDTO.getDiscardedAt() != null ? requestDTO.getDiscardedAt() : LocalDateTime.now())
            .reason(requestDTO.getReason())
            .organizationId(requestDTO.getOrganizationId())
            .status(requestDTO.getStatus())
            .caseType(requestDTO.getCaseType())
            .createdBy(requestDTO.getCreatedBy())
            .build();

        TestCaseDiscardHistory savedHistory = repository.save(history);

        return TestCaseDiscardResponseDTO.builder()
            .id(savedHistory.getId() != null ? savedHistory.getId().toString() : null)
            .discardedBy(savedHistory.getDiscardedBy())
            .discardedAt(savedHistory.getDiscardedAt())
            .reason(savedHistory.getReason())
            .organizationId(savedHistory.getOrganizationId())
            .status(savedHistory.getStatus())
            .caseType(savedHistory.getCaseType())
            .leaderAction(savedHistory.getLeaderAction())
            .leaderComments(savedHistory.getLeaderComments())
            .reviewedBy(savedHistory.getReviewedBy())
            .reviewedAt(savedHistory.getReviewedAt())
            .createdBy(savedHistory.getCreatedBy())
            //.expirationDate(savedHistory.getExpirationDate())
            .build();
        }
}
