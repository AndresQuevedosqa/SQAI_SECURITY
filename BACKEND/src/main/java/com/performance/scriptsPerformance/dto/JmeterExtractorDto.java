package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Define un extractor de variable (JSON Extractor / JSONPostProcessor de JMeter)
 * que captura un valor de la respuesta de un step y lo guarda en una variable
 * para que los steps posteriores puedan referenciarla como ${refName}.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JmeterExtractorDto {

    /** Nombre de la variable JMeter donde se guarda el valor (ej. token, idbooking). */
    private String refName;

    /** Expresion JSONPath a extraer de la respuesta (ej. $.token, $.bookingid). */
    private String jsonPath;

    /** Valor por defecto cuando el JSONPath no encuentra coincidencia. */
    private String defaultValue;
}
