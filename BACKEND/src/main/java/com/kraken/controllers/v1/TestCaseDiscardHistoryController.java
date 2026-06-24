package com.kraken.controllers.v1;


import com.kraken.dto.requests.v1.TestCaseDiscardRequestDTO;
import com.kraken.dto.responses.v1.TestCaseDiscardResponseDTO;
import com.kraken.models.TestCaseDiscardHistory;
import com.kraken.services.v1.TestDiscardHistoryService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping ("/api/v1/test-cases/discard-history")
public class TestCaseDiscardHistoryController {

    @Autowired
    private TestDiscardHistoryService service;

    @GetMapping
    public List<TestCaseDiscardHistory> getHistorial (@RequestParam String orgId){
        return service.obtenerHistorial(orgId);
    }

    @GetMapping("/visible")
    public List<TestCaseDiscardHistory> getHistorialVisible(){
        return service.obtenerHistoriaVisible();
    }

    @GetMapping("/api/v1/test-cases/discard-history/expiring")
    public List<TestCaseDiscardHistory> getExpiringCases(){
        return service.getNextToExpire();
    }

    @PostMapping
    public ResponseEntity<TestCaseDiscardResponseDTO> createDiscardHistory(@Valid @RequestBody TestCaseDiscardRequestDTO requestDTO) {
        TestCaseDiscardResponseDTO response = service.createDiscardHistory(requestDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
