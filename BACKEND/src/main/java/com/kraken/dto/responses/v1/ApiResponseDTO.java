package com.kraken.dto.responses.v1;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

//Se crea esta estructura para que las IA contengan una estructura uniforme de salida.
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponseDTO<T> {
    private boolean success;
    private int status;
    private String message;
    private List<ApiError> errors;
    private T data;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApiError {
        private String message;
        private String field;
    }
}
