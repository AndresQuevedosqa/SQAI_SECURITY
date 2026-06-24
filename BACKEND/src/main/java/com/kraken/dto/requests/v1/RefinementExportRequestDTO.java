package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefinementExportRequestDTO {

    @NotEmpty(message = "Debe enviar al menos un id para exportar")
    private List<Long> ids;

    // Default a "pdf" si no se envía. Frontend puede omitir este campo.
    private String format = "pdf";
}
