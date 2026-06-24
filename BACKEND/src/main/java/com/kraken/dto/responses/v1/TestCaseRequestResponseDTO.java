/**
 * DTO de respuesta que representa la información detallada de una solicitud de generación o modificación de casos de prueba.
 * Este DTO se utiliza en operaciones de consulta para devolver información completa sobre solicitudes de generación o modificación de casos de prueba, incluyendo
 * detalles del prompt, resultados, métricas de tokens, estado de los casos de prueba
 * y trazabilidad temporal.
 * 
 * Los timestamps se devuelven convertidos a la zona horaria local de Bogotá (America/Bogota).
 */

package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonGetter;
import com.kraken.utilities.DateUtil;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class TestCaseRequestResponseDTO {

    private Long id;
    private String requestId;
    private String prompt;
    private String inputUser;
    private String fileText;
    private String output;
    private String error;
    private String modelUsed;
    private String provider;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;
    private Integer testCasesCount;
    private Integer acceptedTestCases;
    private Integer modifiedTestCases;
    private Integer discardedTestCases;
    private String createdById;
    private String createdBy;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime reviewEndDate;
    
    private LocalDateTime createdAt;
    
    private LocalDateTime updatedAt;

    /**
     * JSON getter para reviewEndDate: convierte a hora local de Bogotá.
     */
    @JsonGetter("reviewEndDate")
    public String getReviewEndDateFormatted() {
        return DateUtil.toLocalFormattedISO(this.reviewEndDate);
    }

    /**
     * JSON getter para createdAt: convierte a hora local de Bogotá.
     */
    @JsonGetter("createdAt")
    public String getCreatedAtFormatted() {
        return DateUtil.toLocalFormattedISO(this.createdAt);
    }

    /**
     * JSON getter para updatedAt: convierte a hora local de Bogotá.
     */
    @JsonGetter("updatedAt")
    public String getUpdatedAtFormatted() {
        return DateUtil.toLocalFormattedISO(this.updatedAt);
    }
}
