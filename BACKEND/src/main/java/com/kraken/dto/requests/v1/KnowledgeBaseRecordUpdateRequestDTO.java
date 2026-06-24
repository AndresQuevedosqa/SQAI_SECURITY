package com.kraken.dto.requests.v1;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Size;

public record KnowledgeBaseRecordUpdateRequestDTO(
        @Size(max = 255, message = "El sector no puede superar 255 caracteres")
        String sector,

        @JsonAlias({"service"})
        @Size(max = 255, message = "El servicio no puede superar 255 caracteres")
        String servicio,

        @JsonAlias({"flow", "flujoNegocio"})
        @Size(max = 500, message = "El flujo no puede superar 500 caracteres")
        String flujo,

        @JsonAlias({"title", "titulo"})
        @Size(max = 500, message = "El título no puede superar 500 caracteres")
        String titulo,

        @JsonAlias({"description", "resumenDescripcion"})
        String resumenDescripcion,

        @Size(max = 255, message = "El estándar transversal no puede superar 255 caracteres")
        String testStandardTransversal,

        @Size(max = 100, message = "El formato de salida no puede superar 100 caracteres")
        String outputTypeFormat,

        String detail,

        @Size(max = 255, message = "El tipo de prueba no puede superar 255 caracteres")
        String testType,

        @JsonAlias({"isAprovve"})
        Boolean isApprove,

        @Size(max = 36, message = "approvedBy no puede superar 36 caracteres")
        String approvedBy,

        @Size(max = 100, message = "sourceTestCaseId no puede superar 100 caracteres")
        String sourceTestCaseId
) {
}
