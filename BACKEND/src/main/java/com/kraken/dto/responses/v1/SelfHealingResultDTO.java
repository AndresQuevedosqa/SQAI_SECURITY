package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class SelfHealingResultDTO {
    private String locatorOriginal;
    @Builder.Default
    private List<HealedLocatorDTO> alternativas = new ArrayList<>();
    private HealedLocatorDTO locatorSeleccionado;
    private String source;
    private String nivelConfianza;
    private Boolean requiereValidacion;
    private String estrategia;
}
