package com.kraken.dto.export;

import lombok.*;

/**
 * FEAT-06 Sprint 1, B-03: DTO para representar un paso de caso de prueba.
 * 
 * Estructura esperada en campo JSON test_cases.steps:
 * [
 *   {"action": "Navega a login", "expected_result": "Se carga la página"},
 *   {"action": "Ingresa credenciales", "expected_result": "Se valida usuario"}
 * ]
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StepDTO {
    
    private String action;
    
    private String expected_result;
    
}
